package dev.cinder.visuals;

import dev.cinder.basefinding.setting.ProfileColor;

import dev.cinder.basefinding.render.Color;
import dev.cinder.basefinding.render.Render3D;
import dev.cinder.basefinding.render.ShapeMode;

import dev.cinder.fabric.mixin.LightStorageAccessor;
import dev.cinder.fabric.mixin.ChunkToNibbleArrayMapAccessor;
import dev.cinder.fabric.mixin.ChunkLightProviderAccessor;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.chunk.ChunkToNibbleArrayMap;
import net.minecraft.world.chunk.ChunkNibbleArray;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.state.property.Properties;
import dev.cinder.fabric.ui.CinderNotifications;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.Heightmap;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class LoadedChunkDetectors {
    private LoadedChunkDetectors() {}

    public static final class ChunkFinder extends VisualModule {
        public int mergeRadius = 4;
        public boolean notifications = true;
        public boolean beam = false;
        private final ProfileColor markerColor = new ProfileColor("Color", "Color of detected chunks.", 0xFFFFB224);
        public int color = 0xFFB224; public int colorAlpha = 255;

    private final LongSet hits = new LongOpenHashSet();
    private final LongSet announced = new LongOpenHashSet();
    private final Long2IntOpenHashMap seen = new Long2IntOpenHashMap();
    private final Long2LongOpenHashMap appeared = new Long2LongOpenHashMap();
    private LongSet flags = LongSet.of();
    private int cursor;
    private int ticks;
    private boolean dirty;
    private int builtRadius;

    @Override public String id() { return "chunk_finder"; }

    public void update(MinecraftClient mc) {
        if (enabled() && mc.world != null && mc.player != null) {
            this.ticks++;
            int view = mc.options.getViewDistance().getValue();
            ChunkPos center = mc.player.getChunkPos();
            int width = view * 2 + 1;
            int area = width * width;
            if (area > 0) {
                for (int i = 0; i < 8; i++) {
                    int index = this.cursor % area;
                    this.cursor = (this.cursor + 1) % area;
                    int x = center.x + index % width - view;
                    int z = center.z + index / width - view;
                    WorldChunk chunk = mc.world.getChunkManager().getChunk(x, z, ChunkStatus.FULL, false);
                    if (chunk != null && !chunk.isEmpty()) {
                        long key = ChunkPos.toLong(x, z);
                        this.seen.putIfAbsent(key, this.ticks);
                        boolean settled = this.ticks - this.seen.get(key) >= 200;
                        if (settled && hasFullHive(chunk)) {
                            if (this.hits.add(key)) {
                                this.dirty = true;
                            }

                            if (this.announced.add(key)) {
                                this.announce(x, z);
                            }
                        } else if (this.hits.remove(key)) {
                            this.dirty = true;
                        }
                    }
                }

                if (this.hits.removeIf(keyx -> outside(keyx, center, view))) {
                    this.dirty = true;
                }

                this.seen.keySet().removeIf(keyx -> outside(keyx, center, view));
                if (this.dirty || this.mergeRadius != this.builtRadius) {
                    this.rebuild();
                }
            }
        }
    }

    private void rebuild() {
        this.dirty = false;
        this.builtRadius = this.mergeRadius;
        if (this.hits.size() < 2) {
            this.flags = new LongOpenHashSet(this.hits);
        } else {
            int radius = Math.max(1, this.builtRadius);
            LongSet out = new LongOpenHashSet();
            LongSet visited = new LongOpenHashSet();
            LongIterator iterator = this.hits.iterator();

            while (iterator.hasNext()) {
                long start = iterator.next();
                if (visited.add(start)) {
                    LongArrayList group = new LongArrayList();
                    LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
                    queue.enqueue(start);

                    while (!queue.isEmpty()) {
                        long key = queue.dequeueLong();
                        group.add(key);
                        int cx = ChunkPos.getPackedX(key);
                        int cz = ChunkPos.getPackedZ(key);

                        for (int dx = -radius; dx <= radius; dx++) {
                            for (int dz = -radius; dz <= radius; dz++) {
                                if (dx != 0 || dz != 0) {
                                    long next = ChunkPos.toLong(cx + dx, cz + dz);
                                    if (this.hits.contains(next) && visited.add(next)) {
                                        queue.enqueue(next);
                                    }
                                }
                            }
                        }
                    }

                    out.add(group.size() == 1 ? group.getLong(0) : middle(group));
                }
            }

            this.flags = out;
        }
    }

    private static long middle(LongArrayList group) {
        long sx = 0L;
        long sz = 0L;

        for (int i = 0; i < group.size(); i++) {
            sx += ChunkPos.getPackedX(group.getLong(i));
            sz += ChunkPos.getPackedZ(group.getLong(i));
        }

        return ChunkPos.toLong((int)Math.round((double)sx / group.size()), (int)Math.round((double)sz / group.size()));
    }

    private static boolean hasFullHive(WorldChunk chunk) {
        for (ChunkSection section : chunk.getSectionArray()) {
            if (section != null && !section.isEmpty() && section.getBlockStateContainer().hasAny(ChunkFinder::fullHive)) {
                for (int x = 0; x < 16; x++) {
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            if (fullHive(section.getBlockState(x, y, z))) {
                                return true;
                            }
                        }
                    }
                }
            }
        }

        return false;
    }

    private static boolean fullHive(BlockState state) {
        return (state.isOf(Blocks.BEEHIVE) || state.isOf(Blocks.BEE_NEST))
            && state.contains(Properties.HONEY_LEVEL)
            && state.get(Properties.HONEY_LEVEL) == 5;
    }

    private static boolean outside(long key, ChunkPos center, int view) {
        return Math.abs(ChunkPos.getPackedX(key) - center.x) > view || Math.abs(ChunkPos.getPackedZ(key) - center.z) > view;
    }

    private void announce(int x, int z) {
        if (notifications) {
            CinderNotifications.push("Chunk Finder", "X " + (x * 16 + 8) + "  Z " + (z * 16 + 8),
                    CinderNotifications.Type.INFO);
        }
    }

    @Override public void clear() {
        this.hits.clear();
        this.announced.clear();
        this.seen.clear();
        this.appeared.clear();
        this.flags = LongSet.of();
        this.cursor = 0;
        this.ticks = 0;
        this.dirty = false;
        this.builtRadius = this.mergeRadius;
    }

        private static double markerHeight(net.minecraft.client.world.ClientWorld world, int x, int z) {
            if (world == null) return 55.0;
            int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
            if (top <= world.getBottomY()) return 55.0;
            var below = new net.minecraft.util.math.BlockPos(x, top - 1, z);
            return world.getBlockState(below).getFluidState().isEmpty() ? Math.max(55.0, top + .04) : 55.0;
        }

        public void renderOriginal(Render3D renderer) {
      appeared.keySet().removeIf(key -> !flags.contains(key));
      if (!flags.isEmpty()) {
         long now = System.currentTimeMillis();
         Color base = markerColor.read(color, 255);
         double pulse = 0.82 + 0.18 * Math.sin(now / 420.0);
         double spin = now / 2600.0;
         LongIterator var10 = flags.iterator();

         while (var10.hasNext()) {
            long key = var10.next();
            long since = this.appeared.computeIfAbsent(key, k -> now);
            double fade = Math.min(1.0, (now - since) / 350.0);
            double ease = 1.0 - Math.pow(1.0 - fade, 3.0);
            double x1 = ChunkPos.getPackedX(key) * 16.0;
            double z1 = ChunkPos.getPackedZ(key) * 16.0;
            double x2 = x1 + 16.0;
            double z2 = z1 + 16.0;
            double cx = x1 + 8.0;
            double cz = z1 + 8.0;
            double y = this.markerHeight(MinecraftClient.getInstance().world, (int)cx, (int)cz);
            if (renderer.inView(x1, y - 1.0, z1, x2, y + 1.0, z2)) {
               renderer.quad(x1, y, z1, x1, y, z2, x2, y, z2, x2, y, z1, base.withAlpha((int)(34.0 * ease)));
               renderer.disc(cx, y + 0.01, cz, 0.0, 8.0 * (0.6 + 0.4 * ease), base.withAlpha((int)(120.0 * pulse * ease)), base.withAlpha(0), 40);
               renderer.setLineWidth(2.5F);
               Color edge = base.withAlpha((int)(235.0 * ease));
               double arm = 4.0;
               corner(renderer, x1, z1, arm, arm, y, edge);
               corner(renderer, x2, z1, -arm, arm, y, edge);
               corner(renderer, x2, z2, -arm, -arm, y, edge);
               corner(renderer, x1, z2, arm, -arm, y, edge);
               renderer.setLineWidth(2.0F);
               hexagon(renderer, cx, cz, y + 0.02, 2.4 * ease, spin, base.withAlpha((int)(255.0 * ease)));
               hexagon(renderer, cx, cz, y + 0.02, 1.2 * ease, -spin, Color.WHITE.withAlpha((int)(170.0 * pulse * ease)));
               if (this.beam) {
                  renderer.beam(cx, cz, y, y + 80.0, 0.28, base.withAlpha((int)(200.0 * ease)), pulse);
               }
            }
         }

         renderer.setLineWidth(2.0F);
      }
   }

   private static void corner(Render3D renderer, double x, double z, double ax, double az, double y, Color color) {
      renderer.line(x, y, z, x + ax, y, z, color);
      renderer.line(x, y, z, x, y, z + az, color);
   }

   private static void hexagon(Render3D renderer, double cx, double cz, double y, double radius, double rotation, Color color) {
      if (!(radius <= 0.01)) {
         for (int i = 0; i < 6; i++) {
            double a0 = rotation + (Math.PI / 3) * i;
            double a1 = a0 + (Math.PI / 3);
            renderer.line(cx + Math.cos(a0) * radius, y, cz + Math.sin(a0) * radius, cx + Math.cos(a1) * radius, y, cz + Math.sin(a1) * radius, color);
         }
      }
   }

    }

    public static final class LightFinder extends VisualModule {
        public int maxY = 0;
        public int minLight = 1;
        public int range = 8;
        public int maxBlocks = 20000;
        public int updateInterval = 20;
        public PassiveChunkDetector.ShapeMode shapeMode = PassiveChunkDetector.ShapeMode.Lines;
        private final ProfileColor dimSetting = new ProfileColor("Dim Color", "Color for light level 1.", 0x50282832);
        public int dimColor = 0x282832; public int dimColorAlpha = 80, brightColorAlpha = 120;
        private final ProfileColor brightSetting = new ProfileColor("Bright Color", "Color for light level 15.", 0x78FFFF32);
        public int brightColor = 0xFFFF32;

        private volatile List<LitBlock> litBlocks = List.of();
        private int timer;
        private long[] pendingKeys;
        private int pendingIndex;
        private int perTick = 1;
        private List<LitBlock> building;
        private boolean first = true;
        private net.minecraft.client.world.ClientWorld world;

        @Override public String id() { return "light_finder"; }

        @Override public void clear() {
            timer = 0;
            litBlocks = List.of();
            pendingKeys = null;
            building = null;
            first = true;
            world = null;
        }

        public void update(MinecraftClient mc, long deadline) {
            if (!enabled() || mc.world == null || mc.player == null) return;
            this.world = mc.world;
            try {
                if (this.pendingKeys == null) {
                    if (this.timer-- > 0) {
                        return;
                    }

                    long[] keys = this.arrays(mc) == null ? new long[0] : this.arrays(mc).keySet().toLongArray();
                    if (this.first) {
                        this.first = false;
                        this.pendingKeys = keys;
                        this.pendingIndex = 0;
                        this.building = new ArrayList<>();
                        this.collectStep(mc, keys.length);
                        return;
                    }

                    this.pendingKeys = keys;
                    this.pendingIndex = 0;
                    this.building = new ArrayList<>();
                    this.perTick = Math.max(1, (keys.length + this.updateInterval - 1) / Math.max(1, this.updateInterval));
                }

                this.collectStep(mc, this.perTick);
            } catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger(LightFinder.class).error("LightFinder failed to read light data", e);
                this.litBlocks = List.of();
                this.pendingKeys = null;
                this.timer = this.updateInterval;
            }
        }

        private Long2ObjectMap<ChunkNibbleArray> arrays(MinecraftClient mc) {
            if (mc.world.getLightingProvider().get(LightType.BLOCK) instanceof ChunkLightProvider<?, ?> provider) {
                ChunkToNibbleArrayMap<?> storage = ((LightStorageAccessor)(Object)((ChunkLightProviderAccessor)(Object)provider)
                        .cinder$getLightStorage())
                    .cinder$getStorage();
                return ((ChunkToNibbleArrayMapAccessor)(Object)storage).cinder$getArrays();
            } else {
                return null;
            }
        }

        private void collectStep(MinecraftClient mc, int count) {
            Long2ObjectMap<ChunkNibbleArray> arrays = this.arrays(mc);
            int playerChunkX = mc.player.getChunkPos().x;
            int playerChunkZ = mc.player.getChunkPos().z;
            int chunkRange = this.range;
            int yLimit = this.maxY;
            int min = this.minLight;
            int limit = this.maxBlocks;
            List<LightFinder.LitBlock> result = this.building;
            int end = Math.min(this.pendingKeys.length, this.pendingIndex + count);
            boolean full = false;

            label77:
            while (this.pendingIndex < end && !full && arrays != null) {
                long key = this.pendingKeys[this.pendingIndex++];
                ChunkNibbleArray array = arrays.get(key);
                if (array != null && !array.isUninitialized()) {
                    ChunkSectionPos section = ChunkSectionPos.from(key);
                    if (section.getMinY() < yLimit
                        && Math.abs(section.getSectionX() - playerChunkX) <= chunkRange
                        && Math.abs(section.getSectionZ() - playerChunkZ) <= chunkRange
                        && mc.world.getChunkManager().getChunk(section.getSectionX(), section.getSectionZ(), ChunkStatus.FULL, false) != null) {
                        for (int x = 0; x < 16; x++) {
                            for (int y = 0; y < 16; y++) {
                                int worldY = section.getMinY() + y;
                                if (worldY >= yLimit) {
                                    break;
                                }

                                for (int z = 0; z < 16; z++) {
                                    int level = array.get(x, y, z);
                                    if (level >= min) {
                                        result.add(new LightFinder.LitBlock(section.getMinX() + x, worldY, section.getMinZ() + z, level));
                                        if (result.size() >= limit) {
                                            full = true;
                                            continue label77;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (full || arrays == null || this.pendingIndex >= this.pendingKeys.length) {
                this.litBlocks = result;
                this.pendingKeys = null;
                this.building = null;
                this.timer = 0;
            }
        }

        public void renderOriginal(Render3D renderer) {
            if (world == null) return;
            Color dim = dimSetting.read(dimColor, 80);
            Color bright = brightSetting.read(brightColor, 120);
            Color[] palette = new Color[16];
            ShapeMode mode = ShapeMode.valueOf(shapeMode.name());

            for (int level = 1; level < 16; level++) {
                palette[level] = dim.lerp(bright, (level - 1) / 14.0);
            }

            for (LitBlock block : litBlocks) {
                if (!world.getChunkManager().isChunkLoaded(block.x >> 4, block.z >> 4)) continue;
                Color color = palette[Math.max(1, Math.min(15, block.level))];
                renderer.box(block.x, block.y, block.z, block.x + 1, block.y + 1, block.z + 1, color, color, mode);
            }
        }

        private record LitBlock(int x, int y, int z, int level) {}
    }
}
