package dev.cinder.visuals;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import dev.cinder.fabric.ui.CinderNotifications;
import static dev.cinder.fabric.ui.CinderNotifications.Type.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.RandomSplitter;
import net.minecraft.util.math.random.Xoroshiro128PlusPlusRandom;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public abstract class PassiveChunkDetector extends VisualModule {
    public enum ShapeMode { Lines, Sides, Both }

    public ShapeMode shapeMode = ShapeMode.Both;
    private static final int RADIUS = 8;
    
    private final Map<Long, List<Marker>> markers = new HashMap<>();
    private ClientWorld world;
    private final LoadedChunkScan work = new LoadedChunkScan();

    record Marker(int x, int y, int z, double height, int width, int length, int colorSlot) {}

    @Override public void clear() {
        markers.clear();
        world = null;
        work.clear();
    }

    public final void update(MinecraftClient client) { update(client, Long.MAX_VALUE); }

    public final void update(MinecraftClient client, long deadline) {
        if (!enabled() || client.world == null || client.player == null) return;
        if (world != client.world) {
            clear();
            world = client.world;
        }
        if (this instanceof BlockEsp blocks) { blocks.tickLayer(client, deadline); return; }
        if (this instanceof LightEsp light) { light.tickSnapshot(client); return; }
        if (!prepare(client)) {
            markers.clear();
            work.clear();
            return;
        }
        int radius = this instanceof LightEsp light ? Math.clamp(light.renderRadius, 1, 16) : this instanceof SuspiciousEsp || this instanceof BlockNotifier ? Math.min(32, client.options.getClampedViewDistance() + 2) : RADIUS;
        var center = client.player.getChunkPos();
        var chunk = work.next(world, center, radius, !(this instanceof SuspiciousEsp) && !(this instanceof BlockNotifier));
        markers.keySet().removeIf(key -> work.outside(key)
                || !world.getChunkManager().isChunkLoaded(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)));
        if (chunk == null) {
            cancelScan();
            return;
        }
        long key = chunk.getPos().toLong();
        var found = scan(client, chunk, deadline);
        if (found == null) return;
        work.complete();
        if (found.isEmpty()) markers.remove(key);
        else if (!found.equals(markers.get(key))) markers.put(key, found);
    }

    public final void prioritize(int x, int z) {
        if (enabled()) work.prioritize(x, z);
    }

    void cancelScan() {}
    List<Marker> scan(MinecraftClient client, WorldChunk chunk, long deadline) { return scan(client, chunk); }

    boolean prepare(MinecraftClient client) { return true; }
    abstract List<Marker> scan(MinecraftClient client, WorldChunk chunk);
    abstract int color(int slot);
    double height(Marker marker) { return marker.height; }
    int y(Marker marker) { return marker.y; }

    @Override public final void frame(VisualContext context, VisualRenderer renderer) {
        if (this instanceof BlockEsp) return;
        if (this instanceof LightEsp light) { light.drawSnapshot(renderer); return; }
        int shown = 0;
        if (this instanceof SuspiciousEsp) return;
        for (var entry : markers.entrySet()) {
            long key = entry.getKey();
            if (world == null || world.getChunkManager().getChunk(ChunkPos.getPackedX(key),
                    ChunkPos.getPackedZ(key), ChunkStatus.FULL, false) == null) continue;
            for (Marker marker : entry.getValue()) {
                int y = y(marker);
                int color = 0xFF000000 | color(marker.colorSlot);
                var low = new VisualContext.Vec3(marker.x, y, marker.z);
                var high = low.add(marker.width, height(marker), marker.length);
                if (this instanceof SuspiciousEsp suspicious) {
                    suspicious.drawBox(context, renderer, low, high, marker.colorSlot);
                } else {
                    float alpha = 150f / 255;
                    if (shapeMode != ShapeMode.Lines) renderer.boxSides(low, high, color, alpha, true);
                    if (shapeMode != ShapeMode.Sides) outline(renderer, low, high, color, 1.5f, alpha);
                }
                if (++shown >= 192) return;
            }
        }
    }

    static void outline(VisualRenderer renderer, VisualContext.Vec3 low, VisualContext.Vec3 high, int color, float width) {
        outline(renderer, low, high, color, width, .59f);
    }

    static void outline(VisualRenderer renderer, VisualContext.Vec3 low, VisualContext.Vec3 high,
                        int color, float width, float alpha) {
        var corners = new VisualContext.Vec3[8];
        for (int i = 0; i < 8; i++) corners[i] = new VisualContext.Vec3(
                (i & 1) == 0 ? low.x() : high.x(), (i & 2) == 0 ? low.y() : high.y(),
                (i & 4) == 0 ? low.z() : high.z());
        for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit <= 4; bit <<= 1) {
                if ((i & bit) == 0) renderer.lineDepth(corners[i], corners[i | bit], width, color, alpha, true);
            }
        }
    }

    public static final class SuspiciousEsp extends PassiveChunkDetector {
        public boolean wanderingTraders = true, villagers = true, llamas = true, pillagers = true;
        public boolean deepslate = true, rotatedDeepslate = true, vines = true, amethyst = true, kelp = true;
        public int deepslateMinY = 16, deepslateMaxY = 128, kelpThreshold = 10;
        public boolean tracers = false;
        public int traderColor = 0xFF0000, villagerColor = 0x00FF00, llamaColor = 0xFFA500; public int traderColorAlpha = 150, villagerColorAlpha = 150, llamaColorAlpha = 150, deepslateColorAlpha = 150, rotatedColorAlpha = 150, vineColorAlpha = 150, amethystColorAlpha = 150, kelpColorAlpha = 150;
        public int deepslateColor = 0x00C8FF, rotatedColor = 0xFF00FF;
        public int vineColor = 0x00FF00, amethystColor = 0xB400FF, kelpColor = 0x00FFFF;
        private record Mob(net.minecraft.entity.Entity entity, int colorSlot) {}
        private List<Mob> mobs = List.of();
        private int settings;

        @Override public String id() { return "suspicious_esp"; }
        @Override public void clear() { super.clear(); mobs = List.of(); }
        @Override int color(int slot) {
            return switch (slot) {
                case 0 -> deepslateColor;
                case 1 -> rotatedColor;
                case 2 -> vineColor;
                case 3 -> amethystColor;
                case 4 -> kelpColor;
                case 5 -> traderColor;
                case 6 -> villagerColor;
                default -> llamaColor;
            };
        }

        @Override boolean prepare(MinecraftClient client) {
            int signature = java.util.Objects.hash(deepslate, rotatedDeepslate, vines, amethyst, kelp,
                    deepslateMinY, deepslateMaxY, kelpThreshold);
            if (signature != settings) {
                settings = signature;
                super.markers.clear();
                super.work.clear();
            }
            var found = new ArrayList<Mob>();
            for (var entity : client.world.getEntities()) {
                int slot = -1;
                if (wanderingTraders && entity instanceof net.minecraft.entity.passive.WanderingTraderEntity
                        || pillagers && entity instanceof net.minecraft.entity.mob.PillagerEntity) slot = 5;
                else if (villagers && (entity instanceof net.minecraft.entity.passive.VillagerEntity
                        || entity instanceof net.minecraft.entity.mob.ZombieVillagerEntity)) slot = 6;
                else if (llamas && entity instanceof net.minecraft.entity.passive.LlamaEntity) slot = 7;
                if (slot >= 0) found.add(new Mob(entity, slot));

            }
            mobs = found;
            return deepslate || rotatedDeepslate || vines || amethyst || kelp;
        }

        void drawBox(VisualContext context, VisualRenderer renderer, VisualContext.Vec3 low, VisualContext.Vec3 high, int slot) {
            int tint = 0xFF000000 | color(slot);
            float alpha = 150f / 255;
            if (shapeMode != ShapeMode.Lines) renderer.boxSides(low, high, tint, alpha, true);
            if (shapeMode != ShapeMode.Sides) outline(renderer, low, high, tint, 1.5f, alpha);
            if (tracers) renderer.lineDepth(context.camera(), low.mix(high, .5), 1, tint, alpha, true);
        }

        private static boolean vine(net.minecraft.block.Block block) {
            return block == Blocks.VINE || block == Blocks.TWISTING_VINES || block == Blocks.TWISTING_VINES_PLANT
                    || block == Blocks.WEEPING_VINES || block == Blocks.WEEPING_VINES_PLANT;
        }

        private static boolean stone(net.minecraft.block.Block block) {
            return block == Blocks.DEEPSLATE || block == Blocks.COBBLED_DEEPSLATE
                    || block == Blocks.POLISHED_DEEPSLATE || block == Blocks.DEEPSLATE_BRICKS
                    || block == Blocks.DEEPSLATE_TILES;
        }

        private int classify(BlockState state, int y) {
            Block block = state.getBlock();
            if (amethyst && block == Blocks.AMETHYST_CLUSTER) return 3;
            else if (vines && vine(block)) return 2;
            boolean inRange = y >= deepslateMinY && y <= deepslateMaxY;
            if (!inRange) return -1;
            else if (rotatedDeepslate && stone(block) && state.contains(net.minecraft.state.property.Properties.AXIS)
                    && state.get(net.minecraft.state.property.Properties.AXIS) != net.minecraft.util.math.Direction.Axis.Y) return 1;
            else return deepslate && block == Blocks.DEEPSLATE ? 0 : -1;
        }

        public void observe(MinecraftClient client, BlockPos pos, BlockState next) {
            if (!enabled() || client.world == null || super.world != client.world) return;
            long key = ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4);
            var hits = new ArrayList<Marker>(super.markers.getOrDefault(key, List.of()));
            hits.removeIf(m -> m.colorSlot != 4 && m.x == pos.getX() && m.y == pos.getY() && m.z == pos.getZ());
            int slot = classify(next, pos.getY());
            if (slot >= 0) hits.add(new Marker(pos.getX(), pos.getY(), pos.getZ(), 1, 1, 1, slot));
            if (hits.isEmpty()) super.markers.remove(key);
            else super.markers.put(key, hits);
        }

        public void renderOriginal(dev.cinder.basefinding.render.Render3D renderer) {
            var client = MinecraftClient.getInstance();
            if (client.world == null || client.player == null) return;
            var here = client.player.getChunkPos();
            int viewDistance = client.options.getClampedViewDistance();
            var shape = dev.cinder.basefinding.render.ShapeMode.valueOf(shapeMode.name());
            for (var entry : super.markers.entrySet()) {
                long key = entry.getKey();
                int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                if (Math.abs(cx - here.x) > viewDistance || Math.abs(cz - here.z) > viewDistance
                        || !client.world.getChunkManager().isChunkLoaded(cx, cz)) continue;
                for (Marker marker : entry.getValue()) {
                    var color = dev.cinder.basefinding.render.Color.fromPacked(0x96000000 | color(marker.colorSlot));
                    renderer.box(marker.x, marker.y, marker.z, marker.x + marker.width,
                            marker.y + marker.height, marker.z + marker.length, color, color, shape);
                    if (tracers && marker.colorSlot != 4)
                        renderer.tracer(marker.x + .5, marker.y + .5, marker.z + .5, color);
                }
            }
            for (var mob : mobs) {
                if (mob.entity().isRemoved()) continue;
                var color = dev.cinder.basefinding.render.Color.fromPacked(0x96000000 | color(mob.colorSlot()));
                var box = mob.entity().getBoundingBox();
                renderer.box(box, color, color, shape);
                if (tracers) {
                    var center = box.getCenter();
                    renderer.tracer(center.x, center.y, center.z, color);
                }
            }
        }

        @Override List<Marker> scan(MinecraftClient client, WorldChunk chunk) {
            var hits = new ArrayList<Marker>();
            var sections = chunk.getSectionArray();
            var pos = chunk.getPos();
            int grown = 0;
            for (int i = 0; i < sections.length; i++) {
                var section = sections[i];
                if (!section.getBlockStateContainer().hasAny(state -> {
                    var block = state.getBlock();
                    return block == Blocks.KELP || block == Blocks.AMETHYST_CLUSTER || vine(block) || stone(block);
                })) continue;
                for (int y = 0; y < 16; y++) {
                    int height = chunk.getBottomY() + i * 16 + y;
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            var state = section.getBlockState(x, y, z);
                            var block = state.getBlock();
                            if (kelp && block == Blocks.KELP && state.get(net.minecraft.state.property.Properties.AGE_25) == 25) {
                                grown++;
                            }
                            int slot = classify(state, height);
                            if (slot >= 0) hits.add(new Marker(pos.getStartX() + x, height, pos.getStartZ() + z, 1, 1, 1, slot));
                        }
                    }
                }
            }
            if (kelp && grown >= kelpThreshold) hits.add(new Marker(pos.getStartX(), 63, pos.getStartZ(), .1, 16, 16, 4));
            return hits;
        }
    }

    public static final class BlockEsp extends PassiveChunkDetector implements dev.cinder.basefinding.BlockLayerScanner.Consumer {
        public String blocks = "";
        public int color = 0xFFFFFF;
        public boolean tracers = false;
        public float fillAlpha = .2f, lineWidth = 1.5f, boxSize = 1f;
        public boolean individualBoxes = false, glow = true, distanceFade = true, revealAnimation = true;
        public String blockColors = "", tracerColors = "";
        public float range = 2048;
        private final Set<net.minecraft.block.Block> targets = new HashSet<>();
        private String configured, configuredColors, configuredTracerColors;
        private final it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap palette = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
        private final it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap tracerPalette = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
        private static final int DRAW_LIMIT = 192;
        private static final double NEAR_PLANE_OFFSET = .15;
        private final Marker[] nearest = new Marker[DRAW_LIMIT];
        private final double[] distances = new double[DRAW_LIMIT];
        private record Column(int x, int z, int width, int length, int block) {}
        private record MeshCache(List<List<Marker>> neighborhood, BlockEspGeometry.Mesh mesh) {}
        private final Map<Marker, MeshCache> meshes = new java.util.LinkedHashMap<>(256, .75f, true);
        private final List<List<Marker>> neighborhood = new ArrayList<>(9);
        private final Map<Marker, Long> appeared = new java.util.LinkedHashMap<>(256, .75f, true);

        private final dev.cinder.basefinding.BlockLayer layer = new dev.cinder.basefinding.BlockLayer(
            new dev.cinder.basefinding.BlockLayer.Palette() {
                @Override public int color(Object kind) {
                    return 0xFF000000 | BlockEsp.this.color((Integer)kind);
                }
                @Override public int tracerColor(Object kind) {
                    return 0xFF000000 | tracerPalette.getOrDefault(((Integer)kind).intValue(), BlockEsp.this.color((Integer)kind));
                }
            }, () -> MinecraftClient.getInstance().world);
        private boolean layerRegistered;

        void tickLayer(MinecraftClient client, long deadline) {
            String old = configured;
            boolean ready = prepare(client);
            if (!ready) {
                if (layerRegistered) dev.cinder.basefinding.BlockLayerScanner.unregister(this);
                layerRegistered = false;
                layer.clear();
                return;
            }
            if (!layerRegistered) {
                layerRegistered = true;
                dev.cinder.basefinding.BlockLayerScanner.register(this);
            } else if (!java.util.Objects.equals(old, configured)) {
                layer.clear();
                dev.cinder.basefinding.BlockLayerScanner.rescan();
            }
            dev.cinder.basefinding.BlockLayerScanner.tick(client, deadline);
            layer.pruneLoaded(client.world);
        }

        @Override public boolean wants(BlockState state) { return targets.contains(state.getBlock()); }
        @Override public void found(long pos, BlockState state) {
            layer.put(pos, net.minecraft.registry.Registries.BLOCK.getRawId(state.getBlock()));
        }
        @Override public void removed(long pos) { layer.remove(pos); }
        @Override public void reset() { layer.clear(); }
        @Override public void chunkScanned(long chunkKey, java.util.function.LongPredicate stillThere) {
            layer.retainChunk(chunkKey, stillThere);
        }

        public void renderOriginal(dev.cinder.basefinding.render.Render3D renderer, float delta) {
            layer.render(renderer, delta, !individualBoxes, glow, distanceFade, revealAnimation,
                Math.clamp(lineWidth, .5f, 5f), Math.clamp(fillAlpha, 0f, 1f), boxSize,
                Math.clamp(range, 16f, 2048f), shapeMode != ShapeMode.Sides, shapeMode != ShapeMode.Lines);
            if (tracers) layer.renderTracers(renderer, Math.clamp(range, 16f, 2048f));
            renderer.setLineWidth(2f);
        }

        @Override public void clear() {
            super.clear();
            if (layerRegistered) dev.cinder.basefinding.BlockLayerScanner.unregister(this);
            layerRegistered = false;
            layer.clear();
            appeared.clear();
            meshes.clear();
            neighborhood.clear();
        }

        private void drawNearest(VisualContext context, VisualRenderer renderer) {
            if (super.world == null) return;
            var camera = context.camera();
            int count = 0;
            double rangeSquared = range * (double) range;
            for (var entry : super.markers.entrySet()) {
                long key = entry.getKey();
                if (!super.world.getChunkManager().isChunkLoaded(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key))) continue;
                for (Marker marker : entry.getValue()) {
                    double dx = marker.x + marker.width * .5 - camera.x();
                    double dy = marker.y + marker.height * .5 - camera.y();
                    double dz = marker.z + marker.length * .5 - camera.z();
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance > rangeSquared || count == DRAW_LIMIT && distance >= distances[count - 1]) continue;
                    int i = Math.min(count, DRAW_LIMIT - 1);
                    while (i > 0 && distance < distances[i - 1]) {
                        nearest[i] = nearest[i - 1];
                        distances[i] = distances[i - 1];
                        i--;
                    }
                    nearest[i] = marker;
                    distances[i] = distance;
                    count = Math.min(count + 1, DRAW_LIMIT);
                }
            }
            VisualContext.Vec3 origin = null;
            if (tracers) {
                var view = MinecraftClient.getInstance().gameRenderer.getCamera();
                double yaw = Math.toRadians(view.getYaw()), pitch = Math.toRadians(view.getPitch());
                origin = camera.add(-Math.sin(yaw) * Math.cos(pitch) * NEAR_PLANE_OFFSET,
                        -Math.sin(pitch) * NEAR_PLANE_OFFSET, Math.cos(yaw) * Math.cos(pitch) * NEAR_PLANE_OFFSET);
            }
            int faceBudget = 16384;
            for (int i = 0; i < count; i++) {
                Marker marker = nearest[i];
                nearest[i] = null;
                var low = new VisualContext.Vec3(marker.x, marker.y, marker.z);
                var high = low.add(marker.width, marker.height, marker.length);
                int tint = 0xFF000000 | color(marker.colorSlot);
                double distance = Math.sqrt(distances[i]);
                float fade = distanceFade ? (float) Math.clamp((distance - 64) / 192, 0, 1) : 0;
                float alpha = 1 - .55f * fade * fade;
                if (revealAnimation) {
                    long now = context.nowMs();
                    long born = appeared.computeIfAbsent(marker, ignored -> now);
                    if (appeared.size() > DRAW_LIMIT * 4) appeared.remove(appeared.keySet().iterator().next());
                    float inverse = 1 - Math.clamp((now - born) / 150f, 0, 1);
                    alpha *= 1 - inverse * inverse * inverse;
                }
                if (alpha < .02f) continue;
                float width = distanceFade ? lineWidth * (1 - .3f * (float)Math.min(1, distance / 256)) : lineWidth;
                var mesh = individualBoxes ? null : mesh(marker);
                if (individualBoxes) {
                    double half = Math.clamp(boxSize, .1, 2) * .5;
                    int limit = Math.min(faceBudget, marker.width * marker.length * (int)marker.height);
                    int drawn = 0;
                    for (int y = 0; y < marker.height && drawn < limit; y++) {
                        for (int z = 0; z < marker.length && drawn < limit; z++) {
                            for (int x = 0; x < marker.width && drawn < limit; x++, drawn++) {
                                var center = low.add(x + .5, y + .5, z + .5);
                                drawBox(renderer, center.add(-half, -half, -half), center.add(half, half, half),
                                        tint, width, alpha, false);
                            }
                        }
                    }
                    faceBudget -= drawn;
                } else if (mesh == null) {
                    drawBox(renderer, low, high, tint, width, alpha, glow);
                } else {
                    if (shapeMode != ShapeMode.Lines && mesh.faces().size() <= faceBudget) {
                        for (var face : mesh.faces()) renderer.modelQuad(face, tint, fillAlpha * alpha, true);
                        faceBudget -= mesh.faces().size();
                    }
                    if (shapeMode != ShapeMode.Sides) for (var edge : mesh.edges()) {
                        if (glow) renderer.lineDepth(edge.from(), edge.to(), width * 3, tint, alpha * .18f, true);
                        renderer.lineDepth(edge.from(), edge.to(), width, tint, alpha, true);
                    }
                }
                if (origin != null) {
                    int tracerTint = 0xFF000000 | tracerPalette.getOrDefault(marker.colorSlot, tint & 0xFFFFFF);
                    renderer.lineDepth(origin, low.mix(high, .5), .025f, tracerTint, .7f, true);
                }
            }
        }


        private void drawBox(VisualRenderer renderer, VisualContext.Vec3 low, VisualContext.Vec3 high,
                             int tint, float width, float alpha, boolean halo) {
            if (shapeMode != ShapeMode.Lines) renderer.boxSides(low, high, tint, fillAlpha * alpha, true);
            if (shapeMode != ShapeMode.Sides) {
                if (halo) outline(renderer, low, high, tint, width * 3, alpha * .18f);
                outline(renderer, low, high, tint, width, alpha);
            }
        }

        private BlockEspGeometry.Mesh mesh(Marker box) {
            int cx = box.x >> 4, cz = box.z >> 4;
            neighborhood.clear();
            for (int x = cx - 1; x <= cx + 1; x++) for (int z = cz - 1; z <= cz + 1; z++) {
                var boxes = super.markers.get(ChunkPos.toLong(x, z));
                neighborhood.add(boxes != null && super.world.getChunkManager().isChunkLoaded(x, z) ? boxes : List.of());
            }
            var cached = meshes.get(box);
            if (cached != null) {
                boolean current = true;
                for (int i = 0; i < 9; i++) current &= neighborhood.get(i) == cached.neighborhood.get(i);
                if (current) return cached.mesh;
            }
            var nearby = new ArrayList<Marker>();
            for (var boxes : neighborhood) for (Marker candidate : boxes) {
                if (!candidate.equals(box) && candidate.colorSlot == box.colorSlot
                        && candidate.x <= box.x + box.width && candidate.x + candidate.width >= box.x
                        && candidate.y <= box.y + box.height && candidate.y + candidate.height >= box.y
                        && candidate.z <= box.z + box.length && candidate.z + candidate.length >= box.z) nearby.add(candidate);
            }
            BlockEspGeometry.Mesh mesh = nearby.isEmpty() ? null : BlockEspGeometry.build(box, (x, y, z) -> {
                if (contains(box, x, y, z)) return true;
                for (var other : nearby) if (contains(other, x, y, z)) return true;
                return false;
            });
            if (meshes.size() >= DRAW_LIMIT) meshes.remove(meshes.keySet().iterator().next());
            meshes.put(box, new MeshCache(List.copyOf(neighborhood), mesh));
            return mesh;
        }

        private static boolean contains(Marker box, int x, int y, int z) {
            return x >= box.x && x < box.x + box.width && y >= box.y && y < box.y + box.height
                    && z >= box.z && z < box.z + box.length;
        }

        public BlockEsp() { shapeMode = ShapeMode.Lines; }
        @Override public String id() { return "block_esp"; }
        @Override int color(int slot) { return palette.getOrDefault(slot, color); }
        @Override boolean prepare(MinecraftClient client) {
            if (!blocks.equals(configured)) {
                configured = blocks;
                targets.clear();
                appeared.clear();
                meshes.clear();
                neighborhood.clear();
                super.markers.clear();
                super.work.clear();
                for (String part : blocks.split(",")) {
                    var id = net.minecraft.util.Identifier.tryParse(part.strip());
                    var registry = net.minecraft.registry.Registries.BLOCK;
                    if (id != null && registry.containsId(id) && registry.get(id) != Blocks.AIR)
                        targets.add(registry.get(id));
                }
            }
            if (!blockColors.equals(configuredColors)) {
                configuredColors = blockColors;
                updatePalette(palette, blockColors);
            }
            if (!tracerColors.equals(configuredTracerColors)) {
                configuredTracerColors = tracerColors;
                updatePalette(tracerPalette, tracerColors);
            }
            return !targets.isEmpty();
        }

        private static void updatePalette(it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap palette, String colors) {
            palette.clear();
            if (colors.isEmpty() || !IdentityCosmetics.Field.BLOCK_COLORS.accepts(colors)) return;
            var registry = net.minecraft.registry.Registries.BLOCK;
            for (String assignment : colors.split(",")) {
                int split = assignment.indexOf('=');
                var id = net.minecraft.util.Identifier.tryParse(assignment.substring(0, split).strip());
                if (id != null && registry.containsId(id))
                    palette.put(registry.getRawId(registry.get(id)), Integer.parseInt(assignment.substring(split + 2).strip(), 16));
            }
        }

        @Override List<Marker> scan(MinecraftClient client, WorldChunk chunk) {
            var result = new ArrayList<Marker>();
            var tops = new HashMap<Column, Integer>();
            var pos = chunk.getPos();
            var sections = chunk.getSectionArray();
            for (int i = 0; i < sections.length && result.size() < 128; i++) {
                var section = sections[i];
                if (!section.getBlockStateContainer().hasAny(state -> targets.contains(state.getBlock()))) continue;
                var used = new java.util.BitSet(4096);
                for (int y = 0; y < 16 && result.size() < 128; y++) {
                    for (int z = 0; z < 16 && result.size() < 128; z++) {
                        for (int x = 0; x < 16 && result.size() < 128; x++) {
                            var block = section.getBlockState(x, y, z).getBlock();
                            if (!targets.contains(block) || used.get(y * 256 + z * 16 + x)) continue;
                            int endX = x + 1, endZ = z + 1, endY = y + 1;
                            while (endX < 16 && matches(section, used, block, endX, endX + 1, y, z, z + 1)) endX++;
                            while (endZ < 16 && matches(section, used, block, x, endX, y, endZ, endZ + 1)) endZ++;
                            while (endY < 16 && matches(section, used, block, x, endX, endY, z, endZ)) endY++;
                            for (int fillY = y; fillY < endY; fillY++) {
                                for (int fillZ = z; fillZ < endZ; fillZ++) {
                                    int row = fillY * 256 + fillZ * 16;
                                    used.set(row + x, row + endX);
                                }
                            }
                            int worldY = chunk.getBottomY() + i * 16 + y;
                            int slot = net.minecraft.registry.Registries.BLOCK.getRawId(block);
                            var column = new Column(x, z, endX - x, endZ - z, slot);
                            Integer previous = tops.get(column);
                            Marker below = previous == null ? null : result.get(previous);
                            if (below != null && below.y + below.height == worldY) {
                                result.set(previous, new Marker(below.x, below.y, below.z,
                                        below.height + endY - y, below.width, below.length, slot));
                            } else {
                                tops.put(column, result.size());
                                result.add(new Marker(pos.getStartX() + x, worldY,
                                        pos.getStartZ() + z, endY - y, endX - x, endZ - z, slot));
                            }
                        }
                    }
                }
            }
            return result;
        }

        private static boolean matches(net.minecraft.world.chunk.ChunkSection section, java.util.BitSet used,
                                       net.minecraft.block.Block block, int startX, int endX, int y, int startZ, int endZ) {
            for (int z = startZ; z < endZ; z++) {
                for (int x = startX; x < endX; x++) {
                    if (used.get(y * 256 + z * 16 + x) || !section.getBlockState(x, y, z).isOf(block)) return false;
                }
            }
            return true;
        }

    }

    public static final class LightEsp extends PassiveChunkDetector {
        public int renderRadius = 8;
        public int minLight = 5;
        public boolean denoise = true;
        public int color = 0xFFCC00;
        public int fillOpacity = 50;
        private final dev.cinder.basefinding.SessionWorker<Map<Integer, List<net.minecraft.util.math.Box>>> worker =
                new dev.cinder.basefinding.SessionWorker<>("Cinder-Light");
        private ClientWorld sessionLevel;
        private dev.cinder.basefinding.LightSnapshot collecting;
        private long lastScanTime;
        private int settings;
        private Map<Integer, List<net.minecraft.util.math.Box>> renderData = Map.of();

        @Override public String id() { return "light_debug"; }
        @Override int color(int slot) { return color; }
        @Override List<Marker> scan(MinecraftClient client, WorldChunk chunk) { return List.of(); }

        @Override public void clear() {
            super.clear();
            resetScan();
        }

        private void resetScan() {
            worker.close();
            sessionLevel = null;
            collecting = null;
            renderData = Map.of();
            lastScanTime = 0L;
        }

        void tickSnapshot(MinecraftClient client) {
            int signature = renderRadius * 32 + minLight * 2 + (denoise ? 1 : 0);
            if (sessionLevel != client.world || settings != signature) {
                resetScan();
                sessionLevel = client.world;
                settings = signature;
            }
            worker.poll(result -> renderData = result);
            if (worker.busy()) return;
            long now = System.currentTimeMillis();
            if (collecting == null) {
                if (now - lastScanTime < 1000L) return;
                collecting = new dev.cinder.basefinding.LightSnapshot(client.player.getChunkPos(),
                        Math.clamp(renderRadius, 1, 16), Math.clamp(minLight, 1, 15));
            }
            if (collecting.collect(client.world)) {
                var hits = collecting.hits();
                boolean reduce = denoise;
                int minimum = Math.clamp(minLight, 1, 15);
                collecting = null;
                lastScanTime = now;
                worker.submit(() -> buildBoxes(hits, reduce, minimum));
            }
        }

        void drawSnapshot(VisualRenderer renderer) {
            if (sessionLevel == null) return;
            for (var entry : renderData.entrySet()) {
                float t = Math.clamp(entry.getKey() / 15f, 0, 1);
                int r = Math.round(((color >> 16) & 255) + (255 - ((color >> 16) & 255)) * t);
                int g = Math.round(((color >> 8) & 255) + (255 - ((color >> 8) & 255)) * t);
                int b = Math.round((color & 255) + (255 - (color & 255)) * t);
                int fill = 0xFF000000 | r << 16 | g << 8 | b;
                int stroke = 0xFF000000 | Math.round(r * .45f) << 16 | Math.round(g * .45f) << 8 | Math.round(b * .45f);
                float alpha = Math.clamp(fillOpacity, 0, 100) / 100f * (.5f + .5f * t);
                for (var box : entry.getValue()) {
                    if (!sessionLevel.getChunkManager().isChunkLoaded((int)box.minX >> 4, (int)box.minZ >> 4)) continue;
                    var low = new VisualContext.Vec3(box.minX, box.minY, box.minZ);
                    var high = new VisualContext.Vec3(box.maxX, box.maxY, box.maxZ);
                    if (shapeMode != ShapeMode.Lines) renderer.boxSides(low, high, fill, alpha, true);
                    if (shapeMode != ShapeMode.Sides) outline(renderer, low, high, stroke, 1.5f, 1);
                }
            }
        }
   static Map<Integer, List<net.minecraft.util.math.Box>> buildBoxes(Map<BlockPos, Integer> hits, boolean denoise, int minLight) {
      Set<BlockPos> skip = new HashSet<>();
      if (denoise) {
         for (Map.Entry<BlockPos, Integer> entry : hits.entrySet()) {
            if (Thread.currentThread().isInterrupted()) {
               throw new java.util.concurrent.CancellationException();
            }

            BlockPos source = entry.getKey();
            int light = entry.getValue();
            if (light >= minLight + 1 && light <= minLight + 2 && !skip.contains(source)) {
               boolean stronger = false;

               for (int x = -1; x <= 1 && !stronger; x++) {
                  for (int y = -1; y <= 1 && !stronger; y++) {
                     for (int z = -1; z <= 1; z++) {
                        if (hits.getOrDefault(source.add(x, y, z), 0) > light) {
                           stronger = true;
                           break;
                        }
                     }
                  }
               }

               if (!stronger) {
                  java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
                  queue.add(source);
                  skip.add(source);

                  while (!queue.isEmpty()) {
                     if (Thread.currentThread().isInterrupted()) {
                        throw new java.util.concurrent.CancellationException();
                     }

                     BlockPos pos = queue.removeFirst();

                     for (net.minecraft.util.math.Direction dir : net.minecraft.util.math.Direction.values()) {
                        BlockPos next = pos.offset(dir);
                        int value = hits.getOrDefault(next, 0);
                        if (value >= minLight && value <= light && skip.add(next)) {
                           queue.addLast(next);
                        }
                     }
                  }
               }
            }
         }
      }

      Map<Integer, List<net.minecraft.util.math.Box>> built = new HashMap<>();
      int count = 0;

      for (Map.Entry<BlockPos, Integer> entry : hits.entrySet()) {
         if (Thread.currentThread().isInterrupted()) {
            throw new java.util.concurrent.CancellationException();
         }

         BlockPos pos = entry.getKey();
         if (!skip.contains(pos)) {
            boolean exposed = false;

            for (net.minecraft.util.math.Direction dirx : net.minecraft.util.math.Direction.values()) {
               BlockPos next = pos.offset(dirx);
               if (!hits.containsKey(next) || skip.contains(next)) {
                  exposed = true;
                  break;
               }
            }

            if (exposed) {
               built.computeIfAbsent(entry.getValue(), k -> new ArrayList<>()).add(new net.minecraft.util.math.Box(pos));
               if (++count >= 12000) {
                  break;
               }
            }
         }
      }

      built.replaceAll((light, boxes) -> List.copyOf(boxes));
      return Map.copyOf(built);
   }

    }

    public static final class BlockNotifier extends PassiveChunkDetector {
        public String blocks = "minecraft:spawner,minecraft:ancient_debris,minecraft:diamond_ore,minecraft:deepslate_diamond_ore";
        public int minCount = 1;
        public boolean placed = true;
        public boolean chat = false;

        private String previousBlocks;
        private final Set<Block> targets = new HashSet<>();
        private static final int MAX_KNOWN = 100_000;
        private final it.unimi.dsi.fastutil.longs.LongOpenHashSet known = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        private final Map<Block, Long> lastNotice = new HashMap<>();

        private WorldChunk scanningChunk;
        private int sectionIndex;
        private final Map<Block, Integer> counts = new HashMap<>();
        private final Map<Block, BlockPos> first = new HashMap<>();
        private final it.unimi.dsi.fastutil.longs.LongOpenHashSet pending = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

        @Override public String id() { return "block_notifier"; }
        @Override int color(int slot) { return 0; }
        @Override public void clear() {
            super.clear();
            cancelScan();
            known.clear();
            lastNotice.clear();
        }

        @Override boolean prepare(MinecraftClient client) {
            if (!blocks.equals(previousBlocks)) {
                previousBlocks = blocks;
                super.work.clear();
                cancelScan();
                targets.clear();
                known.clear();
                lastNotice.clear();
                for (String part : blocks.split(",")) {
                    var id = net.minecraft.util.Identifier.tryParse(part.strip());
                    var registry = net.minecraft.registry.Registries.BLOCK;
                    if (id != null && registry.containsId(id) && registry.get(id) != Blocks.AIR)
                        targets.add(registry.get(id));
                }
            }
            return !targets.isEmpty();
        }

        @Override void cancelScan() {
            scanningChunk = null;
            sectionIndex = 0;
            counts.clear();
            first.clear();
            pending.clear();
        }

        @Override List<Marker> scan(MinecraftClient client, WorldChunk chunk) {
            return scan(client, chunk, Long.MAX_VALUE);
        }

        @Override List<Marker> scan(MinecraftClient client, WorldChunk chunk, long deadline) {
            if (scanningChunk != chunk) {
                cancelScan();
                scanningChunk = chunk;
                if (known.size() > MAX_KNOWN) known.clear();
            }

            var sections = chunk.getSectionArray();
            ChunkPos position = chunk.getPos();
            while (sectionIndex < sections.length && System.nanoTime() < deadline) {
                int bottom = chunk.getBottomY() + sectionIndex * 16;
                var section = sections[sectionIndex++];
                if (section.isEmpty() || !section.getBlockStateContainer().hasAny(state -> targets.contains(state.getBlock())))
                    continue;

                for (int x = 0; x < 16; x++) {
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            Block block = section.getBlockState(x, y, z).getBlock();
                            if (!targets.contains(block)) continue;
                            int worldX = position.getStartX() + x, worldY = bottom + y, worldZ = position.getStartZ() + z;
                            long key = BlockPos.asLong(worldX, worldY, worldZ);
                            if (!known.contains(key) && pending.add(key) && counts.merge(block, 1, Integer::sum) == 1)
                                first.put(block, new BlockPos(worldX, worldY, worldZ));
                        }
                    }
                }
            }

            if (sectionIndex < sections.length) return null;
            known.addAll(pending);
            for (var entry : counts.entrySet()) {
                if (entry.getValue() >= minCount)
                    notifyFound(client, entry.getKey(), entry.getValue(), first.get(entry.getKey()));
            }
            cancelScan();
            return List.of();
        }

        public void observe(MinecraftClient client, BlockPos pos, BlockState old, BlockState next) {
            if (!enabled() || client.player == null || old.isOf(next.getBlock()) || !prepare(client)) return;
            boolean wasTarget = targets.contains(old.getBlock());
            boolean isTarget = targets.contains(next.getBlock());
            if (!wasTarget && !isTarget) return;
            if (scanningChunk != null && scanningChunk.getPos().x == (pos.getX() >> 4)
                    && scanningChunk.getPos().z == (pos.getZ() >> 4)) cancelScan();
            known.remove(pos.asLong());
            if (placed && isTarget && known.add(pos.asLong()))
                notifyFound(client, next.getBlock(), 1, pos);
        }

        private void notifyFound(MinecraftClient client, Block block, int count, BlockPos pos) {
            if (!client.world.getBlockState(pos).isOf(block)) {
                known.remove(pos.asLong());
                return;
            }
            long now = System.currentTimeMillis();
            Long last = lastNotice.get(block);
            if (last != null && now - last < 1500L) return;
            lastNotice.put(block, now);
            long distance = Math.round(Math.sqrt(client.player.getBlockPos().getSquaredDistance(pos)));
            var title = Text.literal("Block Found");
            var message = Text.literal((count > 1 ? count + "x " : "") + block.getName().getString()
                    + " at " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " (" + distance + "m)");
            CinderNotifications.push(title.getString(), message.getString(), SUCCESS);
            if (chat) client.player.sendMessage(title.copy().append(": ").append(message), false);
        }
    }

}
