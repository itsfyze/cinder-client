package dev.cinder.visuals;

import dev.cinder.fabric.ui.CinderNotifications;
import dev.cinder.basefinding.render.Color;
import dev.cinder.basefinding.render.Render3D;
import dev.cinder.fabric.PortableFileMoves;
import static dev.cinder.fabric.ui.CinderNotifications.Type.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public abstract class ExplorationEvidence extends VisualModule {
    final Map<Long, Integer> flags = new LinkedHashMap<>();
    private final LoadedChunkScan work = new LoadedChunkScan();
    private int scanSettings;

    @Override public void clear() {
        flags.clear();
        work.clear();
    }

    public void update(MinecraftClient client) {
        if (!enabled() || client.world == null || client.player == null) return;
        var center = client.player.getChunkPos();
        int radius = radius();
        int settings = scanSettings();
        if (settings != scanSettings) {
            clear();
            scanSettings = settings;
        }
        var chunk = work.next(client.world, center, radius, !(this instanceof ActivityChunks) && !(this instanceof ChunkScanner));
        flags.keySet().removeIf(key -> work.outside(key)
                || !client.world.getChunkManager().isChunkLoaded(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)));
        if (chunk == null) return;
        scanned(chunk.getPos().toLong(), scan(client, chunk));
        work.complete();
    }

    public final void prioritize(int x, int z) {
        if (enabled()) work.prioritize(x, z);
    }

    void scanned(long key, int evidence) {
        if (evidence == Integer.MIN_VALUE) flags.remove(key);
        else flags.put(key, evidence);
    }

    int radius() { return 8; }
    abstract int scanSettings();
    abstract int scan(MinecraftClient client, WorldChunk chunk);
    abstract int color();
    abstract String label();
    float opacity() { return .35f; }
    boolean tracer() { return false; }
    int markerHeight(VisualContext context, int evidence) { return evidence; }

    @Override public void frame(VisualContext context, VisualRenderer renderer) {
        int drawn = 0;
        for (var flag : flags.entrySet()) {
            var origin = new VisualContext.Vec3(ChunkPos.getPackedX(flag.getKey()) * 16, markerHeight(context, flag.getValue()),
                    ChunkPos.getPackedZ(flag.getKey()) * 16);
            marker(context, renderer, origin, color(), opacity(), label(), tracer());
            if (++drawn == 64) break;
        }
    }

    private static void marker(VisualContext context, VisualRenderer renderer, VisualContext.Vec3 origin,
                               int color, float opacity, String label, boolean tracer) {
        int tint = 0xFF000000 | color;
        var center = origin.add(8, .5, 8);
        renderer.boxSides(origin, origin.add(16, .12, 16), tint, opacity, true);
        renderer.label(center, label, 1, tint, true);
        if (tracer) renderer.lineDepth(context.camera(), center, 1, tint, .7f, true);
    }

    public static final class ChunkScanner extends ExplorationEvidence {
        public int sensitivity = 2, spreadRadius = 1;
        public int chunkAlpha = 96;
        private static final int UNKNOWN = Integer.MIN_VALUE + 1;
        private final dev.cinder.basefinding.ChunkStackClassifier classifier = new dev.cinder.basefinding.ChunkStackClassifier();
        public int chunkColor = 0xFFFFFF;
        public boolean tracers = true;
        public boolean advancedScanner = false;
        public boolean notifications = true;
        public boolean sound = true;

        private final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet announced =
                new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
        private int pendingNotices;
        public String seed = "";

        private String comparisonSeed;
        private net.minecraft.util.math.random.RandomSplitter deepslate;
        private net.minecraft.util.math.random.RandomSplitter bedrock;

        @Override public String id() { return "chunk_scanner"; }
        @Override int scanSettings() { return sensitivity | (advancedScanner ? 16 : 0); }
        @Override int radius() { return Math.min(32, MinecraftClient.getInstance().options.getClampedViewDistance() + 1); }
        @Override int color() { return chunkColor; }
        @Override String label() { return advancedScanner ? "Seed surface-rule mismatch" : "Stacked stone area"; }
        @Override boolean tracer() { return tracers; }

        private static final int[] SIDE_X = {1, -1, 0, 0}, SIDE_Z = {0, 0, 1, -1};
        private final WorldChunk[] neighbors = new WorldChunk[9];
        private final int[] groupX = new int[4], groupZ = new int[4];
        private final int[] top = new int[256], heights = new int[256], shapes = new int[256];
        private final Block[] walls = new Block[256];
        private Block wall;
        private int groupSize;

        private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap heat = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap visible = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        private final it.unimi.dsi.fastutil.longs.LongOpenHashSet visited = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        private final it.unimi.dsi.fastutil.longs.LongArrayList patch = new it.unimi.dsi.fastutil.longs.LongArrayList();
        private final dev.cinder.basefinding.render.ChunkOverlay chunkOverlay = new dev.cinder.basefinding.render.ChunkOverlay();
        private final dev.cinder.basefinding.render.ChunkAreas chunkAreas = new dev.cinder.basefinding.render.ChunkAreas();
        private int ticks, scannedStackCount;
        private final Map<Long, Integer> stackCounts = new LinkedHashMap<>();

        @Override public void clear() {
            super.clear();
            chunkOverlay.clear();
            stackCounts.clear();
            announced.clear();
            pendingNotices = 0;
            heat.clear();
            visible.clear();
            visited.clear();
            patch.clear();
            ticks = 0;
        }

        @Override public void update(MinecraftClient client) {
            if (!enabled() || client.world == null || client.player == null) return;
            String seedText = seed.strip();
            if (advancedScanner && !seedText.equals(comparisonSeed)) {
                clear();
                comparisonSeed = seedText;
                deepslate = null;
                bedrock = null;
                if (!seedText.isEmpty() && IdentityCosmetics.Field.SEED.accepts(seedText)) {
                    var root = new net.minecraft.util.math.random.Xoroshiro128PlusPlusRandom(Long.parseLong(seedText)).nextSplitter();
                    deepslate = root.split("minecraft:deepslate").nextSplitter();
                    bedrock = root.split("minecraft:bedrock_floor").nextSplitter();
                }
            }
            if (!client.world.getRegistryKey().equals(net.minecraft.world.World.OVERWORLD)) { clear(); return; }
            super.update(client);
            if (++ticks % 5 != 0) return;
            if (pendingNotices > 0 && notifications) {
                CinderNotifications.push("Chunk Scanner", "Suspect chunks scanned: " + pendingNotices, WARNING);
                if (sound) client.getSoundManager().play(net.minecraft.client.sound.PositionedSoundInstance.master(
                        net.minecraft.sound.SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, .4f));
            }
            pendingNotices = 0;
            stackCounts.keySet().retainAll(flags.keySet());
            heat.clear();
            visible.clear();
            visited.clear();
            int r = Math.clamp(spreadRadius, 0, 16);
            for (var position : flags.keySet()) {
                int cx = ChunkPos.getPackedX(position), cz = ChunkPos.getPackedZ(position);
                for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
                    if (client.world.getChunkManager().isChunkLoaded(x, z)) heat.addTo(ChunkPos.toLong(x, z), stackCounts.getOrDefault(position, 1));
                }
            }
            for (long start : heat.keySet()) {
                if (!visited.add(start)) continue;
                patch.clear();
                patch.add(start);
                int max = 0;
                for (int i = 0; i < patch.size(); i++) {
                    long key = patch.getLong(i);
                    max = Math.max(max, heat.get(key));
                    int x = ChunkPos.getPackedX(key), z = ChunkPos.getPackedZ(key);
                    for (int side = 0; side < 4; side++) {
                        long neighbor = ChunkPos.toLong(x + SIDE_X[side], z + SIDE_Z[side]);
                        if (heat.containsKey(neighbor) && visited.add(neighbor)) patch.add(neighbor);
                    }
                }
                for (long key : patch) if (heat.get(key) == max) visible.put(key, max);
            }
        }

        @Override public void frame(VisualContext context, VisualRenderer renderer) {}

        public void renderOriginal(Render3D renderer) {
            var shown = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            if (spreadRadius == 0) for (long key : flags.keySet()) shown.add(key);
            else shown.addAll(visible.keySet());
            int fill = Math.clamp(chunkAlpha, 0, 255) << 24 | (chunkColor & 0xFFFFFF);
            chunkOverlay.draw(renderer, shown, fill);
            if (tracers) {
                renderer.setLineWidth(1.5f);
                chunkAreas.drawTracers(renderer, shown, 63.0, fill);
            }
            renderer.setLineWidth(2f);
        }
        @Override void scanned(long key, int evidence) {
            if (evidence == UNKNOWN) return;
            super.scanned(key, evidence);
            if (evidence == Integer.MIN_VALUE) stackCounts.remove(key);
            else {
                stackCounts.put(key, scannedStackCount);
                if (notifications && announced.add(key)) {
                    if (announced.size() > 4096) announced.removeFirstLong();
                    pendingNotices++;
                }
            }
        }

        private int compareSeed(MinecraftClient client, WorldChunk chunk) {
            if (deepslate == null || chunk.getBottomY() != -64 || chunk.getHeight() != 384
                    || !client.world.getRegistryKey().equals(net.minecraft.world.World.OVERWORLD))
                return Integer.MIN_VALUE;
            var point = new BlockPos.Mutable();
            var pos = chunk.getPos();
            scannedStackCount = 0;
            int anchor = Integer.MIN_VALUE;
            for (int x = pos.getStartX(); x < pos.getStartX() + 16; x++) {
                for (int z = pos.getStartZ(); z < pos.getStartZ() + 16; z++) {
                    for (int y = 1; y <= 7; y++) {
                        var state = chunk.getBlockState(point.set(x, y, z));
                        if (!state.isOf(Blocks.STONE) && !state.isOf(Blocks.DEEPSLATE)) continue;
                        boolean expected = deepslate.split(x, y, z).nextFloat() < (8 - y) / 8f;
                        if (state.isOf(Blocks.DEEPSLATE) != expected) {
                            if (anchor == Integer.MIN_VALUE) anchor = y;
                            scannedStackCount++;
                        }
                    }
                    for (int offset = 1; offset <= 4; offset++) {
                        int y = chunk.getBottomY() + offset;
                        var state = chunk.getBlockState(point.set(x, y, z));
                        if (!state.isOf(Blocks.BEDROCK)) continue;
                        if (bedrock.split(x, y, z).nextFloat() >= (5 - offset) / 5f) {
                            if (anchor == Integer.MIN_VALUE) anchor = y;
                            scannedStackCount++;
                        }
                    }
                }
            }
            return scannedStackCount >= sensitivity ? anchor : Integer.MIN_VALUE;
        }

        @Override int scan(MinecraftClient client, WorldChunk chunk) {
            if (advancedScanner) return compareSeed(client, chunk);
            var pos = chunk.getPos();
            var config = new dev.cinder.basefinding.ChunkStackClassifier.ScanConfig(
                    Math.max(0, client.world.getBottomY()), Math.min(32, client.world.getTopYInclusive()), Math.clamp(sensitivity, 2, 5));
            var result = classifier.scan(client.world, pos.x, pos.z, config);
            if (result == dev.cinder.basefinding.ChunkStackClassifier.UNDECIDED) return UNKNOWN;
            scannedStackCount = result == null ? 0 : result.stacks().length;
            return result == null ? Integer.MIN_VALUE : BlockPos.unpackLongY(result.pos());
        }

        public void chunkArrived(int x, int z) {
            if (!enabled()) return;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    prioritize(x + dx, z + dz);
        }

        public void blockChanged(BlockPos pos, BlockState old, BlockState next) {
            if (!enabled()) return;
            if (advancedScanner) { prioritize(pos.getX() >> 4, pos.getZ() >> 4); return; }
            if (pos.getY() < -1 || pos.getY() > 33 || !(dev.cinder.basefinding.ChunkStackClassifier.matters(old)
                    || dev.cinder.basefinding.ChunkStackClassifier.matters(next))) return;
            for (int cx = (pos.getX() - 2) >> 4; cx <= (pos.getX() + 1) >> 4; cx++)
                for (int cz = (pos.getZ() - 2) >> 4; cz <= (pos.getZ() + 2) >> 4; cz++)
                    prioritize(cx, cz);
        }
    }

    public static final class ActivityChunks extends ExplorationEvidence {
        public int simulationDistance = 4, sensitivity = 40, height = 63, fillIntensity = 40;
        public boolean followMyHeight = false;
        public int color = 0xFF0000; public int colorAlpha = 255;

        public boolean customEvidence = false;
        public boolean countKelp = true, countCaveVines = true, countWeepingVines = true;
        public boolean countBamboo = true, countSugarCane = true, countCactus = true;
        public boolean countCocoa = true, countSweetBerries = true, countNetherWart = true;
        public boolean countCrops = true, countStems = true, countAmethyst = true;
        public boolean countVines = true, countLeaves = true, countPropagules = true;
        public boolean countSoil = true, countEyeblossoms = true, countSnow = true, countIce = true;
        public boolean holeFilter = false;
        public int holeDistance = 2;

        private static final int[] SIDE_X = {1, -1, 0, 0}, SIDE_Z = {0, 0, 1, -1};
        private final Map<Long, Record> records = new LinkedHashMap<>();
        private final it.unimi.dsi.fastutil.longs.LongArrayList distant = new it.unimi.dsi.fastutil.longs.LongArrayList();
        private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap coverage = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap support = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        private final BlockPos.Mutable position = new BlockPos.Mutable();
        private final it.unimi.dsi.fastutil.longs.LongOpenHashSet holes = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        private final BlockPos.Mutable terrainPos = new BlockPos.Mutable();
        private int ticks;

        @Override public void frame(VisualContext context, VisualRenderer renderer) {}

        public void renderOriginal(Render3D renderer) {
           MinecraftClient client = MinecraftClient.getInstance();
           var chunks = flags.keySet();
           if (client.world != null && client.player != null && !chunks.isEmpty()) {
              double y = followMyHeight ? Math.floor(client.player.getY()) + 0.05 : height;
              int fill = fillColor();
              int rgb = fill & 16777215;
              int fillAlpha = fill >>> 24;
              int edgeAlpha = 255;
              double time = System.currentTimeMillis() / 1000.0;
              var keys = chunks.iterator();

              while (keys.hasNext()) {
                 long key = keys.next();
                 int cx = ChunkPos.getPackedX(key);
                 int cz = ChunkPos.getPackedZ(key);
                 double x0 = cx << 4;
                 double z0 = cz << 4;
                 double x1 = x0 + 16.0;
                 double z1 = z0 + 16.0;
                 if (renderer.inView(x0, y - 1.0, z0, x1, y + 1.0, z1)) {
                    double wave = 0.72 + 0.28 * Math.sin(time * 1.8 - (cx + cz) * 0.55);
                    renderer.quad(x0, y, z0, x0, y, z1, x1, y, z1, x1, y, z0, Color.fromPacked((int)Math.round(fillAlpha * wave) << 24 | rgb));
                    boolean north = chunks.contains(ChunkPos.toLong(cx, cz - 1));
                    boolean south = chunks.contains(ChunkPos.toLong(cx, cz + 1));
                    boolean west = chunks.contains(ChunkPos.toLong(cx - 1, cz));
                    boolean east = chunks.contains(ChunkPos.toLong(cx + 1, cz));
                    if (!north) {
                       this.contour(renderer, x0, z0, x1, z0, y, rgb, edgeAlpha);
                    }

                    if (!south) {
                       this.contour(renderer, x0, z1, x1, z1, y, rgb, edgeAlpha);
                    }

                    if (!west) {
                       this.contour(renderer, x0, z0, x0, z1, y, rgb, edgeAlpha);
                    }

                    if (!east) {
                       this.contour(renderer, x1, z0, x1, z1, y, rgb, edgeAlpha);
                    }

                    renderer.setLineWidth(1.0F);
                    if (east) {
                       renderer.line(x1, y + 0.01, z0, x1, y + 0.01, z1, Color.fromPacked(edgeAlpha * 40 / 255 << 24 | rgb));
                    }

                    if (south) {
                       renderer.line(x0, y + 0.01, z1, x1, y + 0.01, z1, Color.fromPacked(edgeAlpha * 40 / 255 << 24 | rgb));
                    }
                 }
              }

              renderer.setLineWidth(2.0F);
           }
        }

        private void contour(Render3D renderer, double xa, double za, double xb, double zb, double y, int rgb, int alpha) {
           renderer.setLineWidth(6.0F);
           renderer.line(xa, y + 0.01, za, xb, y + 0.01, zb, Color.fromPacked(alpha * 55 / 255 << 24 | rgb));
           renderer.setLineWidth(2.0F);
           renderer.line(xa, y + 0.02, za, xb, y + 0.02, zb, Color.fromPacked(alpha * 235 / 255 << 24 | rgb));
        }

        private int fillColor() {
            int argb = 0xFF000000 | color;
            int alpha = Math.round((argb >>> 24) * fillIntensity / 100.0F);
            return Math.max(0, Math.min(255, alpha)) << 24 | argb & 0xFFFFFF;
        }

        @Override public String id() { return "activity_chunks"; }
        @Override int radius() { return Math.min(32, MinecraftClient.getInstance().options.getClampedViewDistance() + 3); }
        @Override int scanSettings() {
            int base = simulationDistance | (holeFilter ? 1 << 26 : 0);
            if (!customEvidence) return base;
            boolean[] enabled = {countKelp, countCaveVines, countWeepingVines, countBamboo, countSugarCane,
                    countCactus, countCocoa, countSweetBerries, countNetherWart, countCrops, countStems,
                    countAmethyst, countVines, countLeaves, countPropagules, countSoil, countEyeblossoms, countSnow, countIce};
            int signature = base | 32;
            for (int i = 0; i < enabled.length; i++) if (enabled[i]) signature |= 1 << (i + 6);
            return signature;
        }
        @Override int color() { return color; }
        @Override float opacity() { return fillIntensity / 100f; }
        @Override int markerHeight(VisualContext context, int evidence) {
            return followMyHeight ? (int)Math.floor(context.self().position().y()) : height;
        }
        @Override String label() { return "Growth coverage gap"; }

        @Override public void clear() {
            super.clear();
            records.clear();
            distant.clear();
            coverage.clear();
            support.clear();
            holes.clear();
            ticks = 0;
        }

        private record Record(boolean clears, int radius, boolean hole, int weight) {}

        @Override void scanned(long key, int evidence) {
            boolean hole = holes.contains(key);
            Record old = removeRecord(key);
            if (evidence == Integer.MIN_VALUE) return;
            int radius = Math.clamp(simulationDistance, 2, 16);
            Record merged = new Record(evidence > 0 || old != null && old.clears(), radius,
                    hole || old != null && old.hole(), Math.max(evidence, old == null ? 0 : old.weight()));
            records.put(key, merged);
            if (merged.hole()) holes.add(key);
            if (merged.clears()) {
                int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                int reach = 2 * merged.radius() + 2;
                for (int dx = -merged.radius(); dx <= merged.radius(); dx++) {
                    for (int dz = -merged.radius(); dz <= merged.radius(); dz++) {
                        coverage.addTo(ChunkPos.toLong(cx + dx, cz + dz), 1);
                    }
                }
                for (int dx = -reach; dx <= reach; dx++) {
                    for (int dz = -reach; dz <= reach; dz++) {
                        support.addTo(ChunkPos.toLong(cx + dx, cz + dz), merged.weight());
                    }
                }
            }
        }

        private Record removeRecord(long key) {
            Record old = records.remove(key);
            holes.remove(key);
            if (old != null && old.clears()) {
                int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                int reach = 2 * old.radius() + 2;
                for (int dx = -old.radius(); dx <= old.radius(); dx++) {
                    for (int dz = -old.radius(); dz <= old.radius(); dz++) {
                        subtract(coverage, ChunkPos.toLong(cx + dx, cz + dz), 1);
                    }
                }
                for (int dx = -reach; dx <= reach; dx++) {
                    for (int dz = -reach; dz <= reach; dz++) {
                        subtract(support, ChunkPos.toLong(cx + dx, cz + dz), old.weight());
                    }
                }
            }
            return old;
        }

        private static void subtract(it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap map, long key, int amount) {
            if (map.containsKey(key)) {
                int value = map.get(key);
                if (value <= amount) map.remove(key);
                else map.put(key, value - amount);
            }
        }

        @Override public void update(MinecraftClient client) {
            if (client.world == null || client.player == null || !enabled()) return;
            super.update(client);
            pruneDistant(client);
            if (++ticks >= 20) {
                ticks = 0;
                flags.clear();
                rebuildDisplaySets(client.world, 2 * Math.clamp(simulationDistance, 2, 16) + 2);
            }
        }

        private void pruneDistant(MinecraftClient client) {
            int reach = client.options.getClampedViewDistance() + 2 * Math.clamp(simulationDistance, 2, 16) + 2;
            var center = client.player.getChunkPos();
            distant.clear();
            for (long key : records.keySet()) {
                if (Math.abs(ChunkPos.getPackedX(key) - center.x) > reach
                        || Math.abs(ChunkPos.getPackedZ(key) - center.z) > reach) distant.add(key);
            }
            for (int i = 0; i < distant.size(); i++) removeRecord(distant.getLong(i));
        }

        private void rebuildDisplaySets(net.minecraft.client.world.ClientWorld level, int reach) {
            for (long key : records.keySet()) {
                int cx = ChunkPos.getPackedX(key);
                int cz = ChunkPos.getPackedZ(key);
                if (level.getChunkManager().isChunkLoaded(cx, cz)
                        && !coverage.containsKey(key)
                        && (!holeFilter || !holeNearby(cx, cz))
                        && support.get(key) >= sensitivity
                        && coveredSides(cx, cz, reach) >= 3) {
                    flags.put(key, support.get(key));
                }
            }
        }


        private int coveredSides(int cx, int cz, int reach) {
            int sides = 0;
            for (int side = 0; side < SIDE_X.length; side++) {
                if (stripCovered(coverage, cx, cz, SIDE_X[side], SIDE_Z[side], reach)) {
                    sides++;
                }
            }
            return sides;
        }

        private static boolean stripCovered(it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap coverage,
                                            int x, int z, int dx, int dz, int reach) {
            for (int depth = 1; depth <= reach; depth++) {
                for (int lateral = -reach; lateral <= reach; lateral++) {
                    if (coverage.containsKey(ChunkPos.toLong(x + dx * depth + dz * lateral,
                            z + dz * depth + dx * lateral))) return true;
                }
            }
            return false;
        }

        public static boolean isGap(int weight, int threshold, int sides) {
            return weight >= threshold && Integer.bitCount(sides) >= 3;
        }

        private record Source(boolean clears, boolean hole, int weight) {}

        private boolean[] evidenceFlags() {
            boolean[] counts = {countKelp, countCaveVines, countWeepingVines, countBamboo, countSugarCane,
                    countCactus, countCocoa, countSweetBerries, countNetherWart, countCrops, countStems,
                    countAmethyst, countVines, countLeaves, countSoil, countPropagules, countEyeblossoms, countSnow, countIce};
            if (!customEvidence) java.util.Arrays.fill(counts, true);
            return counts;
        }

        @Override int scan(MinecraftClient client, WorldChunk chunk) {
            Source source = scanChunk(client.world, chunk);
            long key = chunk.getPos().toLong();
            if (source.hole()) holes.add(key);
            else holes.remove(key);
            return source.weight();
        }

        private boolean holeNearby(int x, int z) {
            int distance = Math.clamp(holeDistance, 0, 8);
            for (int dx = -distance; dx <= distance; dx++)
                for (int dz = -distance; dz <= distance; dz++)
                    if (holes.contains(ChunkPos.toLong(x + dx, z + dz))) return true;
            return false;
        }

   private Source scanChunk(net.minecraft.client.world.ClientWorld level, net.minecraft.world.chunk.WorldChunk chunk) {
      boolean donut = false; // Generic, authorized client-loaded data only.
      boolean[] counts = evidenceFlags();
      int count = 0;
      BlockReader blocks = new BlockReader(level);
      net.minecraft.util.math.ChunkPos pos = chunk.getPos();
      int minX = pos.getStartX();
      int minZ = pos.getStartZ();
      Boolean bloomsOpen = eyeblossomsOpen(level);
      int lateBlooms = 0;
      int settledBlooms = 0;
      net.minecraft.world.chunk.ChunkSection[] sections = chunk.getSectionArray();

      for (int i = 0; i < sections.length; i++) {
         net.minecraft.world.chunk.ChunkSection section = sections[i];
         if (section != null && !section.isEmpty() && section.getBlockStateContainer().hasAny(statex -> kindOf(statex, counts) >= 0)) {
            int baseY = chunk.getBottomY() + (i << 4);

            for (int y = 0; y < 16; y++) {
               for (int z = 0; z < 16; z++) {
                  for (int x = 0; x < 16; x++) {
                     net.minecraft.block.BlockState state = section.getBlockState(x, y, z);
                     int kind = kindOf(state, counts);
                     if (kind >= 0) {
                        if ((kind == 11 || kind == 14) && !blocks.neighborsLoaded(minX + x, minZ + z)) continue;
                        if (kind == 15) {
                           if ((Integer)state.get(net.minecraft.state.property.Properties.AGE_4) < 4) {
                              count++;
                           }
                        } else if (kind == 16) {
                           if (bloomsOpen != null) {
                              if (state.isOf(net.minecraft.block.Blocks.OPEN_EYEBLOSSOM) == bloomsOpen) {
                                 settledBlooms++;
                              } else {
                                 lateBlooms++;
                              }
                           }
                        } else if (owed(blocks, minX + x, baseY + y, minZ + z, state, kind, donut)) {
                           count++;
                        }
                     }
                  }
               }
            }
         }
      }

      if (settledBlooms == 0 && lateBlooms >= 3) {
         count += lateBlooms;
      }

      if ((counts[17] || counts[18]) && chunk.hasHeightmap(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING)) {
         net.minecraft.world.Heightmap heightmap = chunk.getHeightmap(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING);
         int seaLevel = level.getSeaLevel();

         for (int z = 0; z < 16; z++) {
            for (int xx = 0; xx < 16; xx++) {
               int y = heightmap.get(xx, z);
               if (surfaceOwed(level, blocks, minX + xx, y, minZ + z, seaLevel, donut, counts)) {
                  count++;
               }
            }
         }
      }

      boolean hole = this.holeFilter && blocks.neighborsLoaded(pos.getStartX(), pos.getStartZ()) && blocks.neighborsLoaded(pos.getStartX() + 15, pos.getStartZ() + 15) && hasHole(level, pos);
      return new Source(count > 0, hole, count);
   }

   private static int kindOf(net.minecraft.block.BlockState state, boolean[] counts) {
      int kind = classify(state);
      return kind >= 0 && counts[kind] ? kind : -1;
   }

   private static int classify(net.minecraft.block.BlockState state) {
      net.minecraft.block.Block block = state.getBlock();
      if (block == net.minecraft.block.Blocks.KELP) {
         return 0;
      } else if (block == net.minecraft.block.Blocks.CAVE_VINES) {
         return 1;
      } else if (block == net.minecraft.block.Blocks.WEEPING_VINES) {
         return 2;
      } else if (block == net.minecraft.block.Blocks.BAMBOO) {
         return 3;
      } else if (block == net.minecraft.block.Blocks.SUGAR_CANE) {
         return 4;
      } else if (block == net.minecraft.block.Blocks.CACTUS) {
         return 5;
      } else if (block == net.minecraft.block.Blocks.COCOA) {
         return 6;
      } else if (block == net.minecraft.block.Blocks.SWEET_BERRY_BUSH) {
         return 7;
      } else if (block == net.minecraft.block.Blocks.NETHER_WART) {
         return 8;
      } else if (block == net.minecraft.block.Blocks.PUMPKIN_STEM || block == net.minecraft.block.Blocks.MELON_STEM) {
         return 10;
      } else if (block == net.minecraft.block.Blocks.VINE) {
         return 12;
      } else if (block == net.minecraft.block.Blocks.BUDDING_AMETHYST || block == net.minecraft.block.Blocks.AMETHYST_CLUSTER || isBud(state)) {
         return 11;
      } else if (block == net.minecraft.block.Blocks.MANGROVE_PROPAGULE) {
         return state.get(net.minecraft.state.property.Properties.HANGING) ? 15 : -1;
      } else if (block == net.minecraft.block.Blocks.OPEN_EYEBLOSSOM || block == net.minecraft.block.Blocks.CLOSED_EYEBLOSSOM) {
         return 16;
      } else if (block instanceof net.minecraft.block.CropBlock) {
         return 9;
      } else if (block instanceof net.minecraft.block.LeavesBlock) {
         return 13;
      } else {
         return !isGrass(state) && !state.isOf(net.minecraft.block.Blocks.DIRT) ? -1 : 14;
      }
   }

   private static Boolean eyeblossomsOpen(net.minecraft.client.world.ClientWorld level) {
      if (level.getRegistryKey() == net.minecraft.world.World.OVERWORLD && !level.getDimension().hasFixedTime()) {
         int time = Math.floorMod(level.getTimeOfDay(), 24000);
         boolean open = time >= 12600 && time < 23401;
         int since = open ? time - 12600 : Math.floorMod(time - 23401, 24000);
         return since >= 4000 ? open : null;
      } else {
         return null;
      }
   }

   private static boolean owed(BlockReader blocks, int x, int y, int z, net.minecraft.block.BlockState state, int kind, boolean donut) {
      if (kind == 14) {
         return soilOwed(blocks, x, y, z, state);
      }

      if (donut) {
         if (kind == 0) {
            return blocks.state(x, y + 1, z).isOf(net.minecraft.block.Blocks.WATER) && column(blocks, x, y, z, net.minecraft.block.Blocks.KELP_PLANT, 3) < 3;
         }

         if (kind == 11) {
            return isBud(state);
         }

         if (kind == 1) {
            return false;
         }
      }

      return growthOwed(blocks, x, y, z, state);
   }

   private static boolean growthOwed(BlockReader blocks, int x, int y, int z, net.minecraft.block.BlockState state) {
      net.minecraft.block.Block block = state.getBlock();
      if (block == net.minecraft.block.Blocks.KELP) {
         return (Integer)state.get(net.minecraft.state.property.Properties.AGE_25) < 25 && blocks.state(x, y + 1, z).isOf(net.minecraft.block.Blocks.WATER);
      } else if (block == net.minecraft.block.Blocks.CAVE_VINES || block == net.minecraft.block.Blocks.WEEPING_VINES) {
         return (Integer)state.get(net.minecraft.state.property.Properties.AGE_25) < 25 && blocks.state(x, y - 1, z).isAir();
      } else if (block == net.minecraft.block.Blocks.BAMBOO) {
         return (Integer)state.get(net.minecraft.state.property.Properties.STAGE) == 0
            && blocks.state(x, y + 1, z).isAir()
            && bambooBelow(blocks, x, y, z) + 1 < 16
            && blocks.light(x, y + 1, z) >= 9;
      } else if (block == net.minecraft.block.Blocks.SUGAR_CANE) {
         return blocks.state(x, y + 1, z).isAir() && column(blocks, x, y, z, net.minecraft.block.Blocks.SUGAR_CANE, 3) < 3;
      } else if (block == net.minecraft.block.Blocks.CACTUS) {
         return blocks.state(x, y + 1, z).isAir()
            && ((Integer)state.get(net.minecraft.state.property.Properties.AGE_15) < 15 || column(blocks, x, y, z, net.minecraft.block.Blocks.CACTUS, 3) < 3);
      } else if (block == net.minecraft.block.Blocks.COCOA) {
         return (Integer)state.get(net.minecraft.state.property.Properties.AGE_2) < 2;
      } else if (block == net.minecraft.block.Blocks.NETHER_WART) {
         return (Integer)state.get(net.minecraft.state.property.Properties.AGE_3) < 3;
      } else if (block == net.minecraft.block.Blocks.SWEET_BERRY_BUSH) {
         return (Integer)state.get(net.minecraft.state.property.Properties.AGE_3) < 3 && blocks.light(x, y + 1, z) >= 9;
      } else if (block == net.minecraft.block.Blocks.PUMPKIN_STEM || block == net.minecraft.block.Blocks.MELON_STEM) {
         return (Integer)state.get(net.minecraft.state.property.Properties.AGE_7) < 7 && blocks.light(x, y, z) >= 9;
      } else if (block instanceof net.minecraft.block.CropBlock crop) {
         return !crop.isMature(state) && blocks.light(x, y, z) >= 9;
      } else if (block == net.minecraft.block.Blocks.VINE) {
         return blocks.state(x, y - 1, z).isAir()
            && (
               (Boolean)state.get(net.minecraft.state.property.Properties.NORTH)
                  || (Boolean)state.get(net.minecraft.state.property.Properties.EAST)
                  || (Boolean)state.get(net.minecraft.state.property.Properties.SOUTH)
                  || (Boolean)state.get(net.minecraft.state.property.Properties.WEST)
            );
      } else {
         return !(block instanceof net.minecraft.block.LeavesBlock)
            ? amethystOwed(blocks, x, y, z, state)
            : state.contains(net.minecraft.state.property.Properties.DISTANCE_1_7)
               && state.contains(net.minecraft.state.property.Properties.PERSISTENT)
               && (Integer)state.get(net.minecraft.state.property.Properties.DISTANCE_1_7) == 7
               && !(Boolean)state.get(net.minecraft.state.property.Properties.PERSISTENT);
      }
   }

   private static boolean amethystOwed(BlockReader blocks, int x, int y, int z, net.minecraft.block.BlockState state) {
      if (state.isOf(net.minecraft.block.Blocks.BUDDING_AMETHYST)) {
         for (net.minecraft.util.math.Direction direction : net.minecraft.util.math.Direction.values()) {
            net.minecraft.block.BlockState near = blocks.state(x + direction.getOffsetX(), y + direction.getOffsetY(), z + direction.getOffsetZ());
            if (near.isAir()) {
               return true;
            }

            if (near.isOf(net.minecraft.block.Blocks.WATER) && near.getFluidState().getLevel() == 8) {
               return true;
            }
         }

         return false;
      } else if (isBud(state) && state.contains(net.minecraft.state.property.Properties.FACING)) {
         net.minecraft.util.math.Direction facing = (net.minecraft.util.math.Direction)state.get(net.minecraft.state.property.Properties.FACING);
         return blocks.state(x - facing.getOffsetX(), y - facing.getOffsetY(), z - facing.getOffsetZ()).isOf(net.minecraft.block.Blocks.BUDDING_AMETHYST);
      } else {
         return false;
      }
   }

   private static int column(BlockReader blocks, int x, int y, int z, net.minecraft.block.Block target, int limit) {
      int length = 1;

      while (length < limit && blocks.state(x, y - length, z).isOf(target)) {
         length++;
      }

      return length;
   }

   private static int bambooBelow(BlockReader blocks, int x, int y, int z) {
      int below = 0;

      while (below < 16 && blocks.state(x, y - below - 1, z).isOf(net.minecraft.block.Blocks.BAMBOO)) {
         below++;
      }

      return below;
   }

   private static boolean soilOwed(BlockReader blocks, int x, int y, int z, net.minecraft.block.BlockState state) {
      net.minecraft.block.BlockState upper = blocks.state(x, y + 1, z);
      if (isGrass(state)) {
         return smothers(upper);
      }

      if (state.isOf(net.minecraft.block.Blocks.DIRT) && !smothers(upper) && !upper.getFluidState().isIn(net.minecraft.registry.tag.FluidTags.WATER)) {
         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               for (int ny = y - 1; ny <= y + 3; ny++) {
                  if ((dx != 0 || dz != 0 || ny != y)
                     && isGrass(blocks.state(x + dx, ny, z + dz))
                     && !smothers(blocks.state(x + dx, ny + 1, z + dz))
                     && blocks.light(x + dx, ny + 1, z + dz) >= 9) {
                     return true;
                  }
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static boolean smothers(net.minecraft.block.BlockState upper) {
      if (upper.isOf(net.minecraft.block.Blocks.SNOW) && (Integer)upper.get(net.minecraft.state.property.Properties.LAYERS) == 1) {
         return false;
      } else {
         return upper.getFluidState().getLevel() == 8
            ? true
            : net.minecraft.world.chunk.light.ChunkLightProvider.getRealisticOpacity(net.minecraft.block.Blocks.GRASS_BLOCK.getDefaultState(), upper, net.minecraft.util.math.Direction.UP, upper.getOpacity()) >= 15;
      }
   }

   private static boolean surfaceOwed(net.minecraft.client.world.ClientWorld level, BlockReader blocks, int x, int y, int z, int seaLevel, boolean donut, boolean[] counts) {
      boolean snow = counts[17] && (!donut || !blocks.state(x, y - 1, z).isOf(net.minecraft.block.Blocks.DEEPSLATE));
      return snow && snowOwed(level, blocks, x, y, z, seaLevel) || counts[18] && iceOwed(level, blocks, x, y, z, seaLevel);
   }

   private static boolean snowOwed(net.minecraft.client.world.ClientWorld level, BlockReader blocks, int x, int y, int z, int seaLevel) {
      if (!level.isOutOfHeightLimit(y) && blocks.state(x, y, z).isAir()) {
         if (!holdsSnow(level, blocks.state(x, y - 1, z), new net.minecraft.util.math.BlockPos(x, y - 1, z))) {
            return false;
         }

         net.minecraft.util.math.BlockPos pos = new net.minecraft.util.math.BlockPos(x, y, z);
         return ((net.minecraft.world.biome.Biome)level.getBiome(pos).value()).getPrecipitation(pos, seaLevel) != net.minecraft.world.biome.Biome.Precipitation.SNOW
            ? false
            : calmLight(level, blocks, x, y, z);
      } else {
         return false;
      }
   }

   private static boolean holdsSnow(net.minecraft.client.world.ClientWorld level, net.minecraft.block.BlockState below, net.minecraft.util.math.BlockPos pos) {
      if (below.isIn(net.minecraft.registry.tag.BlockTags.SNOW_LAYER_CANNOT_SURVIVE_ON)) {
         return false;
      } else if (below.isIn(net.minecraft.registry.tag.BlockTags.SNOW_LAYER_CAN_SURVIVE_ON)) {
         return true;
      } else {
         return below.isOf(net.minecraft.block.Blocks.SNOW) && below.get(net.minecraft.state.property.Properties.LAYERS) == 8
            ? true
            : net.minecraft.block.Block.isFaceFullSquare(below.getCollisionShape(level, pos), net.minecraft.util.math.Direction.UP);
      }
   }

   private static boolean iceOwed(net.minecraft.client.world.ClientWorld level, BlockReader blocks, int x, int y, int z, int seaLevel) {
      int water = y - 1;
      if (level.isOutOfHeightLimit(water)) {
         return false;
      }

      net.minecraft.block.BlockState state = blocks.state(x, water, z);
      if (state.getBlock() instanceof net.minecraft.block.FluidBlock && state.getFluidState().getFluid() == net.minecraft.fluid.Fluids.WATER) {
         if (!level.getChunkManager().isChunkLoaded(x - 1 >> 4, z >> 4)
            || !level.getChunkManager().isChunkLoaded(x + 1 >> 4, z >> 4)
            || !level.getChunkManager().isChunkLoaded(x >> 4, z - 1 >> 4)
            || !level.getChunkManager().isChunkLoaded(x >> 4, z + 1 >> 4)) {
            return false;
         } else if (isWater(blocks, x - 1, water, z)
            && isWater(blocks, x + 1, water, z)
            && isWater(blocks, x, water, z - 1)
            && isWater(blocks, x, water, z + 1)) {
            return false;
         } else {
            return ((net.minecraft.world.biome.Biome)level.getBiome(new net.minecraft.util.math.BlockPos(x, y, z)).value()).doesNotSnow(new net.minecraft.util.math.BlockPos(x, water, z), seaLevel)
               ? false
               : calmLight(level, blocks, x, water, z);
         }
      } else {
         return false;
      }
   }

   private static boolean isWater(BlockReader blocks, int x, int y, int z) {
      return blocks.state(x, y, z).getFluidState().isIn(net.minecraft.registry.tag.FluidTags.WATER);
   }

   private static boolean calmLight(net.minecraft.client.world.ClientWorld level, BlockReader blocks, int x, int y, int z) {
      int radius = 5;

      for (int cx = x - radius >> 4; cx <= x + radius >> 4; cx++) {
         for (int cz = z - radius >> 4; cz <= z + radius >> 4; cz++) {
            if (!level.getChunkManager().isChunkLoaded(cx, cz)) {
               return false;
            }
         }
      }

      for (int dx = -radius; dx <= radius; dx++) {
         int restY = radius - Math.abs(dx);

         for (int dy = -restY; dy <= restY; dy++) {
            int restZ = restY - Math.abs(dy);

            for (int dz = -restZ; dz <= restZ; dz++) {
               int emission = blocks.state(x + dx, y + dy, z + dz).getLuminance();
               if (emission != 0 && emission - Math.abs(dx) - Math.abs(dy) - Math.abs(dz) >= 10) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   private static boolean hasHole(net.minecraft.client.world.ClientWorld level, net.minecraft.util.math.ChunkPos pos) {
      BlockReader blocks = new BlockReader(level);
      int bottom = level.getBottomY();
      int top = bottom + level.getHeight();
      int minX = pos.getStartX();
      int minZ = pos.getStartZ();

      for (int x = minX; x < minX + 16; x++) {
         for (int z = minZ; z < minZ + 16; z++) {
            int single = 0;
            int alongX = 0;
            int alongZ = 0;

            for (int y = bottom; y < top; y++) {
               if (singleShaft(level, blocks, x, y, z)) {
                  single++;
               } else {
                  if (shaftEnds(level, blocks, x, y, z, single)) {
                     return true;
                  }

                  single = 0;
               }

               if (wideShaft(level, blocks, x, y, z, 1, 0)) {
                  alongX++;
               } else {
                  if (shaftEnds(level, blocks, x, y, z, alongX)) {
                     return true;
                  }

                  alongX = 0;
               }

               if (wideShaft(level, blocks, x, y, z, 0, 1)) {
                  alongZ++;
               } else {
                  if (shaftEnds(level, blocks, x, y, z, alongZ)) {
                     return true;
                  }

                  alongZ = 0;
               }
            }
         }
      }

      return false;
   }

   private static boolean singleShaft(net.minecraft.client.world.ClientWorld level, BlockReader blocks, int x, int y, int z) {
      return open(level, blocks, x, y, z)
         && !open(level, blocks, x - 1, y, z)
         && !open(level, blocks, x + 1, y, z)
         && !open(level, blocks, x, y, z - 1)
         && !open(level, blocks, x, y, z + 1);
   }

   private static boolean wideShaft(net.minecraft.client.world.ClientWorld level, BlockReader blocks, int x, int y, int z, int stepX, int stepZ) {
      for (int i = 0; i < 3; i++) {
         if (!open(level, blocks, x + stepX * i, y, z + stepZ * i)) {
            return false;
         }
      }

      if (!open(level, blocks, x - stepX, y, z - stepZ) && !open(level, blocks, x + stepX * 3, y, z + stepZ * 3)) {
         for (int ix = 0; ix < 3; ix++) {
            int wx = x + stepX * ix;
            int wz = z + stepZ * ix;
            if (open(level, blocks, wx - stepZ, y, wz - stepX) || open(level, blocks, wx + stepZ, y, wz + stepX)) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private static boolean shaftEnds(net.minecraft.client.world.ClientWorld level, BlockReader blocks, int x, int y, int z, int run) {
      return run >= 2 && open(level, blocks, x, y, z) && !open(level, blocks, x, y - run - 1, z);
   }

   private static boolean open(net.minecraft.client.world.ClientWorld level, BlockReader blocks, int x, int y, int z) {
      return blocks.state(x, y, z).getCollisionShape(level, new net.minecraft.util.math.BlockPos(x, y, z)).isEmpty();
   }

   private static boolean isBud(net.minecraft.block.BlockState state) {
      net.minecraft.block.Block block = state.getBlock();
      return block == net.minecraft.block.Blocks.SMALL_AMETHYST_BUD || block == net.minecraft.block.Blocks.MEDIUM_AMETHYST_BUD || block == net.minecraft.block.Blocks.LARGE_AMETHYST_BUD;
   }

   private static boolean isGrass(net.minecraft.block.BlockState state) {
      return state.isOf(net.minecraft.block.Blocks.GRASS_BLOCK) || state.isOf(net.minecraft.block.Blocks.MYCELIUM);
   }

   private static final class BlockReader {
      private final net.minecraft.client.world.ClientWorld level;
      private net.minecraft.world.chunk.WorldChunk chunk;

      private BlockReader(net.minecraft.client.world.ClientWorld level) {
         this.level = level;
      }

      private net.minecraft.block.BlockState state(int x, int y, int z) {
         if (this.level.isOutOfHeightLimit(y)) {
            return net.minecraft.block.Blocks.VOID_AIR.getDefaultState();
         }

         net.minecraft.world.chunk.WorldChunk at = this.chunkAt(x >> 4, z >> 4);
         if (at == null) {
            return net.minecraft.block.Blocks.BEDROCK.getDefaultState();
         }

         net.minecraft.world.chunk.ChunkSection section = at.getSectionArray()[at.getSectionIndex(y)];
         return section == null ? net.minecraft.block.Blocks.VOID_AIR.getDefaultState() : section.getBlockState(x & 15, y & 15, z & 15);
      }

      private boolean emptySection(int x, int y, int z) {
         if (this.level.isOutOfHeightLimit(y)) return true;
         net.minecraft.world.chunk.WorldChunk at = this.chunkAt(x >> 4, z >> 4);
         if (at == null) {
            return false;
         }

         net.minecraft.world.chunk.ChunkSection section = at.getSectionArray()[at.getSectionIndex(y)];
         return section == null || section.isEmpty();
      }

      private boolean neighborsLoaded(int x, int z) {
         for (int cx = (x - 1) >> 4; cx <= (x + 1) >> 4; cx++)
            for (int cz = (z - 1) >> 4; cz <= (z + 1) >> 4; cz++)
               if (!level.getChunkManager().isChunkLoaded(cx, cz)) return false;
         return true;
      }

      private net.minecraft.world.chunk.WorldChunk chunkAt(int cx, int cz) {
         if (this.chunk != null && this.chunk.getPos().x == cx && this.chunk.getPos().z == cz) {
            return this.chunk;
         }

         net.minecraft.world.chunk.WorldChunk loaded = this.level.getChunkManager().getChunk(cx, cz, net.minecraft.world.chunk.ChunkStatus.FULL, false);
         if (loaded != null) {
            this.chunk = loaded;
         }

         return loaded;
      }

      private int light(int x, int y, int z) {
         int value = Math.max(this.rawLight(net.minecraft.world.LightType.BLOCK, x, y, z), this.rawLight(net.minecraft.world.LightType.SKY, x, y, z));
         if (value < 15 && this.level.getDimension().hasSkyLight()) {
            return this.openSky(x, y, z) ? 15 : value;
         } else {
            return value;
         }
      }

      private int rawLight(net.minecraft.world.LightType layer, int x, int y, int z) {
         net.minecraft.world.chunk.ChunkNibbleArray data = this.level.getLightingProvider().get(layer).getLightSection(net.minecraft.util.math.ChunkSectionPos.from(x >> 4, y >> 4, z >> 4));
         return data != null && !data.isArrayUninitialized() ? data.get(x & 15, y & 15, z & 15) : 0;
      }

      private boolean openSky(int x, int y, int z) {
         int top = this.level.getTopYInclusive();

         for (int ny = y + 1; ny <= top; ny++) {
            if (this.emptySection(x, ny, z)) {
               ny |= 15;
            } else if (this.state(x, ny, z).getOpacity() > 0) {
               return false;
            }
         }

         return true;
      }
   }


    }

    public static final class ActivityInspector extends VisualModule {
        public boolean players = true, ignoreNpcs = true, boxes = true, trails = true, lastSeenBeams = true, notifyPlayers = true;
        public int remember = 5, trailLength = 30, playerColor = 0x5AC8FF, approachingColor = 0xFF5050;
        public boolean ignoreOwnAreas = true;
        public boolean underground = true, notifyUnderground = true, squares = true, beams = true, tracer = true;
        public int belowY = 0, minHits = 8, window = 5, ownRadius = 2, renderY = 63, beamCount = 3;
        public int lowColor = 0x468CFF, highColor = 0xFF463C; public int playerColorAlpha = 255, approachingColorAlpha = 255, lowColorAlpha = 255, highColorAlpha = 255;
        private static final int MAX_RENDERED_TRAIL_SEGMENTS = 1024;
        private final Map<UUID, Seen> seen = new LinkedHashMap<>();
        private final Map<Long, ArrayDeque<Long>> hits = new LinkedHashMap<>();
        private final Map<Long, Long> loadedAt = new LinkedHashMap<>();
        private final Map<Long, Long> lastLight = new LinkedHashMap<>();
        private final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet notifiedSpots =
                new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
        private long lastNotification;
        private long joinedAt;
        private java.util.List<Hotspot> hotspots = java.util.List.of();
        private java.util.List<Seen> hudPlayers = java.util.List.of();
        private java.util.List<Object> rows = java.util.List.of();
        private Object target;
        private int ticks, dwell;
        private net.minecraft.client.world.ClientWorld ownAreaWorld;
        private java.nio.file.Path ownAreaFile;
        private long dwelling = Long.MIN_VALUE;
        private final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet ownAreas =
                new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
        private record Hotspot(long chunk, int score, boolean live) {}
        private record Point(VisualContext.Vec3 position, long time) {}
        private record Distance(long time, double blocks) {}
        private static final class Seen {
            final UUID id;
            Seen(UUID id) { this.id = id; }
            final ArrayDeque<Point> points = new ArrayDeque<>();
            final ArrayDeque<Distance> distances = new ArrayDeque<>();
            long last;
            boolean visible, approaching;
            String name, state = "standing", direction = "N";
            VisualContext.Vec3 lastTickPos;
            double distance;
        }

        @Override public String id() { return "activity_inspector"; }
        @Override public void clear() {
            seen.clear();
            hits.clear();
            loadedAt.clear();
            lastLight.clear();
            notifiedSpots.clear();
            lastNotification = 0;
            joinedAt = 0;
            hotspots = java.util.List.of();
            hudPlayers = java.util.List.of();
            rows = java.util.List.of();
            target = null;
            ticks = dwell = 0;
            dwelling = Long.MIN_VALUE;
            ownAreas.clear();
            ownAreaWorld = null;
            ownAreaFile = null;
        }

        private void loadOwnAreas(MinecraftClient client) {
            ownAreaWorld = client.world;
            ownAreas.clear();
            String dimension = client.world.getRegistryKey().getValue().toString();
            var server = client.getServer();
            var entry = client.getCurrentServerEntry();
            String world;
            if (server != null) {
                world = "local:" + server.getSavePath(net.minecraft.util.WorldSavePath.ROOT).toAbsolutePath().normalize();
            } else if (entry != null && !entry.address.isBlank()) {
                world = "server:" + entry.address.toLowerCase(java.util.Locale.ROOT);
            } else {
                return;
            }
            String key = com.google.common.hash.Hashing.sha256()
                    .hashString(world + "\n" + dimension, java.nio.charset.StandardCharsets.UTF_8).toString();
            ownAreaFile = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()
                    .resolve("cinder-own-areas").resolve(key + ".txt");
            try {
                if (!java.nio.file.Files.exists(ownAreaFile)) return;
                if (java.nio.file.Files.size(ownAreaFile) > 24 * 1024) return;
                for (String line : java.nio.file.Files.readAllLines(ownAreaFile)) {
                    if (ownAreas.size() == 1024) break;
                    ownAreas.add(Long.parseLong(line));
                }
            } catch (java.io.IOException | NumberFormatException error) {
                ownAreas.clear();
                org.slf4j.LoggerFactory.getLogger(ActivityInspector.class).warn("Failed to read own-area history", error);
            }
        }

        private void saveOwnAreas() {
            if (ownAreaFile == null) return;
            java.nio.file.Path temporary = null;
            try {
                var directory = ownAreaFile.getParent();
                java.nio.file.Files.createDirectories(directory);
                temporary = java.nio.file.Files.createTempFile(directory, "areas-", ".tmp");
                try (var writer = java.nio.file.Files.newBufferedWriter(temporary)) {
                    for (var iterator = ownAreas.iterator(); iterator.hasNext();) {
                        writer.write(Long.toString(iterator.nextLong()));
                        writer.newLine();
                    }
                }
                PortableFileMoves.moveReplacing(temporary, ownAreaFile);
            } catch (java.io.IOException error) {
                org.slf4j.LoggerFactory.getLogger(ActivityInspector.class).warn("Failed to save own-area history", error);
            } finally {
                if (temporary != null) {
                    try {
                        java.nio.file.Files.deleteIfExists(temporary);
                    } catch (java.io.IOException error) {
                        org.slf4j.LoggerFactory.getLogger(ActivityInspector.class).warn("Failed to remove own-area temporary file", error);
                    }
                }
            }
        }

        public void chunkLoaded(int x, int z) {
            if (!enabled()) return;
            long key = ChunkPos.toLong(x, z);
            if (!loadedAt.containsKey(key) && loadedAt.size() >= 1024) loadedAt.remove(loadedAt.keySet().iterator().next());
            loadedAt.put(key, System.nanoTime() / 1_000_000L);
            lastLight.remove(key);
        }

        public void observeLight(MinecraftClient client, net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket packet) {
            if (!enabled() || !underground || client.world == null || client.player == null) return;
            int x = packet.getChunkX(), z = packet.getChunkZ();
            if (!client.world.getChunkManager().isChunkLoaded(x, z)) return;
            int bottom = (client.world.getBottomY() >> 4) - 1;
            var data = packet.getData();
            int a = data.getInitedBlock().nextSetBit(0), b = data.getUninitedBlock().nextSetBit(0);
            if ((a < 0 || (bottom + a) * 16 + 15 >= belowY) && (b < 0 || (bottom + b) * 16 + 15 >= belowY)) return;
            long now = System.nanoTime() / 1_000_000L, key = ChunkPos.toLong(x, z);
            if (now - lastLight.getOrDefault(key, Long.MIN_VALUE / 2) < 1000) return;
            if (record(client, x, z, 1, now)) {
                if (!lastLight.containsKey(key) && lastLight.size() >= 1024) lastLight.remove(lastLight.keySet().iterator().next());
                lastLight.put(key, now);
            }
        }

        public static boolean expired(long now, long then, long duration) { return now - then >= duration; }

        public void observe(MinecraftClient client, BlockPos pos, BlockState old, BlockState next) {
            if (!enabled() || !underground || client.player == null || pos.getY() >= belowY
                    || !(old.isAir() && (next.isOpaque() || next.getLuminance() > 0 && next.getFluidState().isEmpty())
                        || next.isAir() && old.isOpaque())) return;
            record(client, pos.getX() >> 4, pos.getZ() >> 4, 2, System.nanoTime() / 1_000_000L);
        }

        private boolean record(MinecraftClient client, int x, int z, int weight, long now) {
            var self = client.player.getChunkPos();
            if (Math.abs(x - self.x) <= ownRadius && Math.abs(z - self.z) <= ownRadius) return false;
            long key = ChunkPos.toLong(x, z);
            if (now - loadedAt.getOrDefault(key, Long.MIN_VALUE / 2) < 2500) return false;
            if (!hits.containsKey(key) && hits.size() >= 256) hits.remove(hits.keySet().iterator().next());
            var times = hits.computeIfAbsent(key, unused -> new ArrayDeque<>());
            while (!times.isEmpty() && expired(now, times.getFirst(), window * 60_000L)) times.removeFirst();
            for (int i = 0; i < weight; i++) {
                if (times.size() >= 256) times.removeFirst();
                times.addLast(now);
            }
            return true;
        }

        private void rankHotspots(long now) {
            if (!underground) {
                hotspots = java.util.List.of();
                return;
            }
            var ranked = new java.util.ArrayList<Hotspot>();
            for (var entry : hits.entrySet()) {
                int x = ChunkPos.getPackedX(entry.getKey()), z = ChunkPos.getPackedZ(entry.getKey());
                int own = entry.getValue().size(), area = own;
                long latest = entry.getValue().isEmpty() ? 0 : entry.getValue().getLast();
                boolean peak = true;
                for (int dx = -1; dx <= 1 && peak; dx++) for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    var events = hits.get(ChunkPos.toLong(x + dx, z + dz));
                    int count = events == null ? 0 : events.size();
                    if (count > own || count == own && (dx < 0 || dx == 0 && dz < 0)) {
                        peak = false;
                        break;
                    }
                    area += count;
                    if (events != null && !events.isEmpty()) latest = Math.max(latest, events.getLast());
                }
                if (ignoreOwnAreas) {
                    for (int dx = -1; dx <= 1 && peak; dx++) for (int dz = -1; dz <= 1; dz++) {
                        if (ownAreas.contains(ChunkPos.toLong(x + dx, z + dz))) peak = false;
                    }
                }
                if (peak && area >= minHits) ranked.add(new Hotspot(entry.getKey(), area, now - latest < 20000L));
            }
            ranked.sort(java.util.Comparator.comparingInt(Hotspot::score).reversed());
            hotspots = java.util.List.copyOf(ranked.subList(0, Math.min(10, ranked.size())));
            if (notifyUnderground && now - lastNotification >= 2000) {
                for (Hotspot spot : hotspots) {
                    if (!notifiedSpots.add(spot.chunk)) continue;
                    if (notifiedSpots.size() > 1024) notifiedSpots.removeFirstLong();
                    lastNotification = now;
                    int x = ChunkPos.getPackedX(spot.chunk) * 16 + 8;
                    int z = ChunkPos.getPackedZ(spot.chunk) * 16 + 8;
                    CinderNotifications.push("Activity Inspector", "Underground activity at X "
                            + x + " Z " + z + " (" + spot.score + " changes)", WARNING);
                    break;
                }
            }
        }

        private int heatColor(int score, float[] low, float[] high) {
            float t = Math.clamp((score - minHits) / Math.max(1f, minHits * 3f), 0, 1);
            float hue = high[0] - low[0];
            if (hue > .5f) hue--;
            if (hue < -.5f) hue++;
            return java.awt.Color.HSBtoRGB(low[0] + hue * t, low[1] + (high[1] - low[1]) * t,
                    low[2] + (high[2] - low[2]) * t);
        }

        private static float[] hsv(int rgb) {
            return java.awt.Color.RGBtoHSB((rgb >>> 16) & 255, (rgb >>> 8) & 255, rgb & 255, null);
        }

        public void drawHud(MinecraftClient client, net.minecraft.client.gui.DrawContext draw) {
            if (!enabled() || client.world == null || client.options.hudHidden || client.currentScreen != null
                    || hudPlayers.isEmpty() && hotspots.isEmpty()) return;
            var font = client.textRenderer;
            int x = Math.max(4, client.getWindow().getScaledWidth() - 172);
            int y = 34, rows = 0;
            draw.drawTextWithShadow(font, "Activity Inspector", x, y, 0xFFFFFFFF);
            if (players) for (Seen entry : hudPlayers) {
                if (!entry.visible) continue;
                if (++rows > 16) return;
                String detail = Math.round(entry.distance) + "m " + entry.direction + " " + (entry.approaching ? "approaching" : entry.state);
                draw.drawTextWithShadow(font, font.trimToWidth(entry.name + "  " + detail, 168),
                        x, y += 11, 0xFF000000 | (entry.approaching ? approachingColor : playerColor));
            }
            float[] low = hsv(lowColor), high = hsv(highColor);
            if (underground) for (Hotspot spot : hotspots) {
                if (++rows > 16) return;
                int cx = ChunkPos.getPackedX(spot.chunk) * 16 + 8, cz = ChunkPos.getPackedZ(spot.chunk) * 16 + 8;
                draw.drawTextWithShadow(font, (spot.live ? "LIVE " : "") + "Signal " + cx + ", " + cz + "  (" + spot.score + ")",
                        x, y += 11, heatColor(spot.score, low, high));
            }
            if (players) for (Seen entry : hudPlayers) {
                if (entry.visible) continue;
                if (++rows > 16) return;
                draw.drawTextWithShadow(font, font.trimToWidth(entry.name, 95) + "  last seen",
                        x, y += 11, 0xFF000000 | playerColor);
            }
        }

        public void update(MinecraftClient client) {
            if (!enabled() || client.world == null || client.player == null) return;
            long now = System.nanoTime() / 1_000_000L;
            if (joinedAt == 0) joinedAt = now;
            hits.values().removeIf(times -> {
                while (!times.isEmpty() && expired(now, times.getFirst(), window * 60_000L)) times.removeFirst();
                return times.isEmpty();
            });
            if (ownAreaWorld != client.world) loadOwnAreas(client);
            long here = client.player.getChunkPos().toLong();
            if (dwelling != here) {
                dwelling = here;
                dwell = 0;
            }
            if (dwell < 600 && ++dwell == 600 && ownAreas.add(here)) {
                if (ownAreas.size() > 1024) ownAreas.removeFirstLong();
                saveOwnAreas();
            }
            if (++ticks % 20 == 0) rankHotspots(now);
            if (!players) {
                seen.clear();
                hudPlayers = java.util.List.of();
                if (target instanceof UUID) target = null;
                buildRows();
                return;
            }
            var present = new java.util.HashSet<UUID>();
            for (var player : client.world.getPlayers()) {
                if (player == client.player || ignoreNpcs && (client.getNetworkHandler() == null
                        || client.getNetworkHandler().getPlayerListEntry(player.getUuid()) == null)) continue;
                if (!seen.containsKey(player.getUuid()) && seen.size() >= 128) continue;
                present.add(player.getUuid());
                var entry = seen.computeIfAbsent(player.getUuid(), Seen::new);
                boolean fresh = !entry.visible && (entry.last == 0 || now - entry.last > 120_000);
                entry.name = player.getName().getString();
                var pos = new VisualContext.Vec3(player.getX(), player.getY(), player.getZ());
                double speed = entry.lastTickPos == null ? 0 : Math.hypot(
                        pos.x() - entry.lastTickPos.x(), pos.z() - entry.lastTickPos.z()) * 20;
                entry.lastTickPos = pos;
                entry.state = player.isGliding() ? "flying" : player.handSwinging ? "building or fighting"
                        : player.isSneaking() ? "sneaking" : speed > 5.5 ? "running"
                        : speed > 0.6 ? "walking" : "standing";
                String[] directions = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
                entry.direction = directions[Math.floorMod(Math.round(Math.toDegrees(Math.atan2(
                        player.getX() - client.player.getX(), client.player.getZ() - player.getZ())) / 45), 8)];
                entry.distance = Math.sqrt(player.squaredDistanceTo(client.player));
                if (expired(now, entry.last, 2500)) entry.distances.clear();
                while (!entry.distances.isEmpty() && expired(now, entry.distances.getFirst().time, 2500))
                    entry.distances.removeFirst();
                entry.approaching = entry.distance < 160 && !entry.distances.isEmpty()
                        && entry.distances.getFirst().blocks - entry.distance > 4;
                if (fresh && notifyPlayers && now - joinedAt > 5000 && now - lastNotification > 1500) {
                    CinderNotifications.push("Activity Inspector", player.getName().getString()
                            + "  " + Math.round(entry.distance) + "m " + entry.direction + "  " + entry.state,
                            entry.approaching ? WARNING : INFO);
                    lastNotification = now;
                }
                if (entry.distances.size() >= 64) entry.distances.removeFirst();
                entry.distances.addLast(new Distance(now, entry.distance));
                entry.last = now;
                entry.visible = true;
                var last = entry.points.peekLast();
                if (last == null || Math.abs(last.position.x() - pos.x()) + Math.abs(last.position.y() - pos.y())
                        + Math.abs(last.position.z() - pos.z()) > 0.6) {
                    if (entry.points.size() >= 600) entry.points.removeFirst();
                    entry.points.addLast(new Point(pos, now));
                }
            }
            for (var item : seen.entrySet()) {
                var entry = item.getValue();
                if (!present.contains(item.getKey())) {
                    entry.visible = false;
                    entry.lastTickPos = null;
                    entry.distances.clear();
                    entry.approaching = false;
                }
                while (!entry.points.isEmpty() && expired(now, entry.points.getFirst().time, trailLength * 1000L)
                        && entry.points.size() > 1) entry.points.removeFirst();
            }
            seen.values().removeIf(entry -> !entry.visible && expired(now, entry.last, remember * 60_000L) && !entry.id.equals(target));
            if (ticks % 10 == 0) {
                var ranked = new java.util.ArrayList<>(seen.values());
                ranked.sort(java.util.Comparator.<Seen, Boolean>comparing(entry -> !entry.visible)
                        .thenComparingDouble(entry -> entry.visible ? entry.distance : -entry.last));
                hudPlayers = java.util.List.copyOf(ranked.subList(0, Math.min(16, ranked.size())));
                buildRows();
            }
        }

        private void buildRows() {
            java.util.List<Object> list = new java.util.ArrayList<>();
            java.util.List<Seen> visible = new java.util.ArrayList<>(), gone = new java.util.ArrayList<>();
            for (Seen entry : seen.values()) (entry.visible ? visible : gone).add(entry);
            visible.sort(java.util.Comparator.comparingDouble(e -> e.distance));
            gone.sort(java.util.Comparator.comparingLong((Seen e) -> e.last).reversed());
            list.addAll(visible);
            list.addAll(hotspots);
            list.addAll(gone);
            rows = java.util.List.copyOf(list.subList(0, Math.min(16, list.size())));
        }

        private static Object key(Object row) {
            return row instanceof Seen entry ? entry.id : ((Hotspot)row).chunk();
        }

        public int presetCount() { return Math.max(1, rows.size()); }
        public boolean presetActive(int index) {
            return index >= 0 && index < rows.size() && key(rows.get(index)).equals(target);
        }
        public void selectPreset(int index) {
            if (index >= 0 && index < rows.size()) {
                Object key = key(rows.get(index));
                target = key.equals(target) ? null : key;
            }
        }

        public String presetName(int index) {
            var mc = MinecraftClient.getInstance();
            if (rows.isEmpty()) return !players && !underground ? "Players and Underground are off" : "Nobody around yet";
            if (index < 0 || index >= rows.size() || mc.player == null) return "";
            Object row = rows.get(index);
            if (row instanceof Seen entry) {
                if (entry.points.isEmpty()) return entry.name;
                var pos = entry.points.getLast().position;
                double dx = pos.x() - mc.player.getX(), dz = pos.z() - mc.player.getZ();
                String where = Math.round(Math.hypot(dx, dz)) + "m " + direction(dx, dz);
                long seconds = Math.max(0, (System.nanoTime() / 1_000_000L - entry.last) / 1000L);
                String ago = seconds < 60 ? seconds + "s" : seconds / 60 + "m";
                return entry.visible ? entry.name + "  " + where + "  " + entry.state + (entry.approaching ? "  approaching" : "")
                    : entry.name + "  seen " + ago + " ago  " + where;
            }
            Hotspot spot = (Hotspot)row;
            double dx = ChunkPos.getPackedX(spot.chunk) * 16 + 8 - mc.player.getX();
            double dz = ChunkPos.getPackedZ(spot.chunk) * 16 + 8 - mc.player.getZ();
            return (spot.live ? "LIVE " : "") + "below Y " + belowY + "  " + spot.score + " changes  "
                + Math.round(Math.hypot(dx, dz)) + "m " + direction(dx, dz);
        }

        private static String direction(double dx, double dz) {
            String[] directions = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
            return directions[Math.floorMod(Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45.0), 8)];
        }

        private Color colorOf(Seen entry) {
            Color base = Color.fromPacked(0xFF000000 | (entry.approaching ? approachingColor : playerColor));
            if (entry.visible) return base;
            float[] hsv = base.toHsv();
            return Color.fromHsv(hsv[0], hsv[1] * .45f, hsv[2] * .85f, 255);
        }

        public int presetColor(int index) {
            if (index < 0 || index >= rows.size()) return 0xFF6A6A6C;
            Object row = rows.get(index);
            return row instanceof Seen entry ? colorOf(entry).packed()
                : heatColor(((Hotspot)row).score, hsv(lowColor), hsv(highColor));
        }

        @Override public void frame(VisualContext context, VisualRenderer renderer) {}

        // Original ActivityInspector tracked-target render behavior adapted to Cinder's stored rows.
        public void renderOriginal(Render3D renderer, float tick) {
            var mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.world == null) return;
            long now = System.nanoTime() / 1_000_000L;
            float pulse = (float)(.5 + .5 * Math.sin(now / 1000.0 * 2.5));
            renderer.setDepthTest(false);
            double y = renderY + .05;
            float[] low = hsv(lowColor), high = hsv(highColor);
            if (underground) for (int i = 0; i < hotspots.size(); i++) {
                Hotspot spot = hotspots.get(i);
                Color color = Color.fromPacked(heatColor(spot.score, low, high));
                double x1 = ChunkPos.getPackedX(spot.chunk) * 16.0, z1 = ChunkPos.getPackedZ(spot.chunk) * 16.0;
                boolean tracked = java.util.Objects.equals(spot.chunk, target);
                if (squares) {
                    renderer.quad(x1,y,z1,x1+16,y,z1,x1+16,y,z1+16,x1,y,z1+16,color.withAlpha(Math.round(40 + 30 * pulse)));
                    renderer.setLineWidth(tracked ? 3f : 2f);
                    renderer.boxLines(x1,y,z1,x1+16,y,z1+16,color.withAlpha(tracked ? 255 : 200));
                }
                if (beams && i < beamCount || tracked)
                    renderer.beam(x1+8,z1+8,y,y+80,tracked ? .6 : .4,color,.75+.25*pulse);
                if (tracked && tracer) renderer.tracer(x1+8,y+1,z1+8,color,2.5f,true);
            }
            long keep = Math.max(1, remember) * 60000L, trailKeep = Math.max(1, trailLength) * 1000L;
            int trailBudget = MAX_RENDERED_TRAIL_SEGMENTS;
            if (players) for (Seen entry : seen.values()) {
                if (entry.points.isEmpty()) continue;
                Color color = colorOf(entry);
                boolean tracked = entry.id.equals(target);
                var last = entry.points.getLast().position;
                double x = last.x(), py = last.y(), z = last.z();
                if (entry.visible) {
                    var player = mc.world.getPlayerByUuid(entry.id);
                    if (player != null) {
                        var pos = player.getLerpedPos(tick);
                        x = pos.x; py = pos.y; z = pos.z;
                        if (boxes) {
                            double w = player.getWidth()/2f+.05, h = player.getHeight()+.05;
                            renderer.boxSides(x-w,py,z-w,x+w,py+h,z+w,color.scaleAlpha(.12+.06*pulse));
                            renderer.setLineWidth(tracked ? 3f : 2f);
                            renderer.boxLines(x-w,py,z-w,x+w,py+h,z+w,color.scaleAlpha(.9));
                        }
                    }
                } else if (lastSeenBeams || tracked) {
                    double fade = Math.max(.2,1.0-(double)(now-entry.last)/keep);
                    renderer.beam(x,z,py,py+40,tracked ? .45 : .3,color.scaleAlpha(fade),.75+.25*pulse);
                }
                if (trails && entry.points.size() >= 2 && trailBudget > 0) {
                    renderer.setLineWidth(2f);
                    Point previous = null;
                    for (Point point : entry.points) {
                        if (previous != null && trailBudget-- > 0) {
                            double a = Math.max(0,1.0-(double)(now-previous.time)/trailKeep);
                            double b = Math.max(0,1.0-(double)(now-point.time)/trailKeep);
                            renderer.lineGradient(previous.position.x(),previous.position.y()+.1,previous.position.z(),
                                point.position.x(),point.position.y()+.1,point.position.z(),color.scaleAlpha(.8*a),color.scaleAlpha(.8*b));
                        }
                        previous = point;
                        if (trailBudget <= 0) break;
                    }
                }
                if (tracked && tracer) renderer.tracer(x,py+1,z,color,2.5f,true);
            }
            renderer.setLineWidth(2f);
        }
    }
}
