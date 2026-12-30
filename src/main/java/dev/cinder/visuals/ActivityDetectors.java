package dev.cinder.visuals;

import net.minecraft.block.*;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.state.property.Properties;
import dev.cinder.fabric.ui.CinderNotifications;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ActivityDetectors {
    private ActivityDetectors() {}

    public static final class MotionScanner extends VisualModule {
        public int sensitivity = 12, memory = 60, ignoreNearMe = 24, cooldown = 120;
        public boolean containers = true, doors = true, furnaces = true, building = true, redstone = true;
        public boolean entities = true, sounds = true;
        public boolean notify = true, chat = false, labels = true, beams = true, tracers = false;
        public int color = 0x78C8FF, busyColor = 0xFF5078;
        public int colorAlpha = 200, busyAlpha = 230;
        public enum Reason {
            CONTAINER("containers opened", 6), DOOR("doors used", 4), FURNACE("furnaces running", 3),
            BUILD("blocks changed", 3), REDSTONE("redstone", 1), VEHICLE("Minecarts or TNT", 2),
            ITEM("items dropped", .5), SOUND("block sounds", 1);

            final String label;
            final double weight;

            Reason(String label, double weight) {
                this.label = label;
                this.weight = weight;
            }
        }

        private static final Reason[] REASONS = Reason.values();
        private final Map<Long, Spot> spots = new LinkedHashMap<>();
        private final Map<Long, Long> notified = new LinkedHashMap<>();
        private long lastDecay;
        private record Event(Reason reason, double x, double y, double z) {}
        private final java.util.ArrayDeque<Event> events = new java.util.ArrayDeque<>();
        private static final class Spot {
            double score, ySum, yWeight;
            long updated;
            final int[] counts = new int[REASONS.length];
            String summary = "";

            void record(Reason reason) {
                int index = reason.ordinal();
                if (counts[index] < 65535) counts[index]++;
                int used = 0;
                var text = new StringBuilder();
                for (int place = 0; place < 3; place++) {
                    int best = -1;
                    for (int i = 0; i < counts.length; i++) {
                        if (counts[i] != 0 && (used & (1 << i)) == 0 && (best < 0 || rank(i) > rank(best))) best = i;
                    }
                    if (best < 0) break;
                    if (place > 0) text.append(" · ");
                    text.append(counts[best]).append(' ').append(REASONS[best].label);
                    used |= 1 << best;
                }
                summary = text.toString();
            }

            private double rank(int i) { return counts[i] * REASONS[i].weight; }
        }

        @Override public String id() { return "motion_scanner"; }
        @Override public void clear() { spots.clear(); notified.clear(); events.clear(); lastDecay = 0; }

        public static double decay(double value, long elapsedMs, int memorySeconds) {
            return value * Math.exp(-Math.max(0, elapsedMs) * 3.0 / (1000 * Math.max(1, memorySeconds)));
        }

        public void observe(MinecraftClient client, BlockPos pos, BlockState old, BlockState next) {
            if (!enabled() || client.player == null || old == next) return;
            Reason reason = reason(old, next);
            if (reason != null) record(client, pos, reason);
        }

        public void record(MinecraftClient client, BlockPos pos, Reason reason) {
            record(client, pos.getX() + .5, pos.getY(), pos.getZ() + .5, reason);
        }

        // Vanilla packet handlers deliver the original event types on the client thread.
        public void record(MinecraftClient client, double x, double y, double z, Reason reason) {
            if (!enabled() || client.player == null || client.world == null || reason == null
                    || !client.world.getChunkManager().isChunkLoaded((int)Math.floor(x) >> 4, (int)Math.floor(z) >> 4)) return;
            events.addLast(new Event(reason, x, y, z));
        }

        private void apply(MinecraftClient client, Event event, long now) {
            double dx = event.x() - client.player.getX(), dz = event.z() - client.player.getZ();
            if (dx * dx + dz * dz < (double)ignoreNearMe * ignoreNearMe) return;
            long key = ChunkPos.toLong((int)Math.floor(event.x()) >> 4, (int)Math.floor(event.z()) >> 4);
            if (!client.world.getChunkManager().isChunkLoaded(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key))) return;
            Spot spot = spots.computeIfAbsent(key, ignored -> new Spot());
            double weight = event.reason().weight;
            spot.score += weight;
            spot.ySum += event.y() * weight;
            spot.yWeight += weight;
            spot.updated = now;
            spot.record(event.reason());
            if (notify && spot.score >= sensitivity && now - notified.getOrDefault(key, 0L) > cooldown * 1000L) {
                notified.put(key, now);
                int x = ChunkPos.getPackedX(key) * 16 + 8, z = ChunkPos.getPackedZ(key) * 16 + 8;
                long distance = Math.round(Math.hypot(client.player.getX() - x, client.player.getZ() - z));
                String message = "Activity at " + x + " " + Math.round(spot.ySum / Math.max(1e-6, spot.yWeight)) + " " + z + " (" + distance + "m): " + spot.summary;
                CinderNotifications.push("Motion Scanner", message, CinderNotifications.Type.WARNING);
                if (chat) client.player.sendMessage(Text.literal("Motion Scanner: " + message), false);
            }
        }

        private Reason reason(BlockState old, BlockState next) {
            Block oldBlock = old.getBlock(), newBlock = next.getBlock();
            if (natural(oldBlock) || natural(newBlock)) return null;
            if (oldBlock != newBlock) return building ? Reason.BUILD : null;
            if (next.contains(Properties.OPEN) && old.get(Properties.OPEN) != next.get(Properties.OPEN))
                return newBlock instanceof BarrelBlock ? (containers ? Reason.CONTAINER : null) : doors ? Reason.DOOR : null;
            if (newBlock instanceof AbstractFurnaceBlock && next.contains(Properties.LIT))
                return furnaces && next.get(Properties.LIT) ? Reason.FURNACE : null;
            return redstone && (next.contains(Properties.POWERED) || next.contains(Properties.LIT)
                    || next.contains(Properties.POWER) || next.contains(Properties.EXTENDED)) ? Reason.REDSTONE : null;
        }

        private static boolean natural(Block block) {
            return block instanceof FluidBlock || block instanceof AbstractFireBlock || block instanceof LeavesBlock
                    || block instanceof PlantBlock || block instanceof AbstractPlantPartBlock || block instanceof SpreadableBlock
                    || block instanceof FarmlandBlock || block instanceof SnowBlock || block instanceof IceBlock
                    || block instanceof FrostedIceBlock || block instanceof VineBlock || block instanceof SugarCaneBlock
                    || block instanceof CactusBlock || block instanceof BambooBlock || block instanceof AmethystClusterBlock
                    || block instanceof Oxidizable || block instanceof CocoaBlock || block instanceof ChorusFlowerBlock
                    || block instanceof ChorusPlantBlock || block instanceof PointedDripstoneBlock
                    || block instanceof DaylightDetectorBlock || block instanceof TurtleEggBlock || block instanceof SculkSpreadable
                    || block instanceof BeehiveBlock || block instanceof BubbleColumnBlock || block instanceof PowderSnowBlock
                    || block == Blocks.DIRT || block instanceof RedstoneOreBlock || block instanceof BigDripleafBlock;
        }

        public void tickClient(MinecraftClient client) {
            if (!enabled() || client.world == null || client.player == null) return;
            long now = System.nanoTime() / 1_000_000L;
            if (lastDecay == 0) lastDecay = now;
            Event event;
            while ((event = events.pollFirst()) != null) apply(client, event, now);
            double factor = decay(1, now - lastDecay, memory);
            lastDecay = now;
            spots.entrySet().removeIf(entry -> {
                entry.getValue().score *= factor;
                return entry.getValue().score < .3 || !client.world.getChunkManager().isChunkLoaded(
                        ChunkPos.getPackedX(entry.getKey()), ChunkPos.getPackedZ(entry.getKey()));
            });
            notified.entrySet().removeIf(entry -> now - entry.getValue() > cooldown * 1000L && !spots.containsKey(entry.getKey()));
        }

        public void renderOriginal(dev.cinder.basefinding.render.Render3D renderer) {
            for (var entry : spots.entrySet()) {
                Spot spot = entry.getValue();
                if (spot.score < sensitivity * .5) continue;
                long key = entry.getKey();
                int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                double heat = Math.clamp((spot.score - sensitivity * .5) / (Math.max(1, sensitivity) * 2.5), 0, 1);
                double y = spot.ySum / Math.max(1e-6, spot.yWeight) + .05;
                var c = dev.cinder.basefinding.render.Color.fromPacked(Math.clamp(colorAlpha,0,255) << 24 | color)
                    .lerp(dev.cinder.basefinding.render.Color.fromPacked(Math.clamp(busyAlpha,0,255) << 24 | busyColor), heat);
                dev.cinder.basefinding.render.ChunkHighlight.draw(renderer, cx, cz, y, c, beams && spot.score >= sensitivity);
                if (tracers && spot.score >= sensitivity)
                    dev.cinder.basefinding.render.ChunkHighlight.tracer(renderer, cx, cz, y, c.scaleAlpha(.8));
            }
        }

        @Override public void frame(VisualContext context, VisualRenderer renderer) {
            if (!labels) return;
            for (var entry : spots.entrySet()) {
                Spot spot = entry.getValue();
                if (spot.score < sensitivity * .5) continue;
                long key = entry.getKey();
                var center = new VisualContext.Vec3(ChunkPos.getPackedX(key) * 16 + 8,
                    spot.ySum / Math.max(1e-6, spot.yWeight) + .05, ChunkPos.getPackedZ(key) * 16 + 8);
                renderer.label(center.add(0, 1.8, 0), "Activity " + Math.round(spot.score), 1, 0xFFFFFFFF, true);
                renderer.label(center.add(0, 1.5, 0), spot.summary, .8f, 0xFFFFFFFF, true);
            }
        }
    }
}