package dev.cinder.basefinding.parity.modules;

import dev.cinder.basefinding.parity.compat.ParityHost;
import dev.cinder.fabric.mixin.ChunkLightProviderAccessor;
import dev.cinder.fabric.mixin.ChunkToNibbleArrayMapAccessor;
import dev.cinder.fabric.mixin.LightStorageAccessor;
import dev.cinder.basefinding.parity.module.Category;
import dev.cinder.basefinding.parity.module.Module;
import dev.cinder.basefinding.parity.render.Color;
import dev.cinder.basefinding.parity.render.Render3D;
import dev.cinder.basefinding.parity.render.ShapeMode;
import dev.cinder.basefinding.parity.setting.ColorSetting;
import dev.cinder.basefinding.parity.setting.EnumSetting;
import dev.cinder.basefinding.parity.setting.IntSetting;
import dev.cinder.basefinding.parity.setting.Setting;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.ChunkToNibbleArrayMap;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.util.math.ChunkSectionPos;

public class LightFinder extends Module {
   private final Setting<Integer> maxY = this.add(new IntSetting("Max Y", "Only show light below this Y level.", 0, -64, 320));
   private final Setting<Integer> minLight = this.add(new IntSetting("Min Light", "Minimum block light level to show.", 1, 1, 15));
   private final Setting<Integer> range = this.add(new IntSetting("Range", "Horizontal range in chunks.", 8, 1, 32));
   private final Setting<Integer> maxBlocks = this.add(new IntSetting("Max Blocks", "Limit of rendered blocks to keep the framerate up.", 20000, 100, 100000));
   private final Setting<Integer> updateInterval = this.add(new IntSetting("Update Interval", "Ticks between light scans.", 20, 1, 200));
   private final Setting<ShapeMode> shapeMode;
   private final Setting<Color> dimColor;
   private final Setting<Color> brightColor;
   private volatile List<LightFinder.LitBlock> litBlocks;
   private int timer;
   private long[] pendingKeys;
   private int pendingIndex;
   private int perTick;
   private List<LightFinder.LitBlock> building;
   private boolean first;

   public LightFinder() {
      super("Light Finder", "Renders block light sections for base finding.", Category.BASE_FINDING);
      this.group("Render");
      this.shapeMode = this.add(new EnumSetting<>("Shape Mode", "How lit blocks are drawn.", ShapeMode.Lines));
      this.dimColor = this.add(new ColorSetting("Dim Color", "Color for light level 1.", new Color(40, 40, 50, 80)));
      this.brightColor = this.add(new ColorSetting("Bright Color", "Color for light level 15.", new Color(255, 255, 50, 120)));
      this.litBlocks = List.of();
      this.perTick = 1;
      this.maxY.onChanged(v -> this.invalidateScan());
      this.minLight.onChanged(v -> this.invalidateScan());
      this.range.onChanged(v -> this.invalidateScan());
      this.maxBlocks.onChanged(v -> this.invalidateScan());
      this.updateInterval.onChanged(v -> this.invalidateScan());
   }

   private void invalidateScan() {
      this.litBlocks = List.of();
      this.pendingKeys = null;
      this.building = null;
      this.pendingIndex = 0;
      this.timer = 0;
   }

   @Override
   public void onEnable() {
      this.timer = 0;
      this.litBlocks = List.of();
      this.pendingKeys = null;
      this.building = null;
      this.first = true;
   }

   @Override
   public void onDisable() {
      this.litBlocks = List.of();
      this.pendingKeys = null;
      this.building = null;
   }

   @Override
   public void onTick() {
      try {
         if (this.timer > 0) {
            this.timer--;
         }
         if (this.pendingKeys == null) {
            if (this.timer > 0) {
               return;
            }

            this.timer = this.updateInterval.get();
            Long2ObjectMap<ChunkNibbleArray> arrays = this.arrays();
            long[] keys = arrays == null ? new long[0] : arrays.keySet().toLongArray();
            if (this.first) {
               this.first = false;
               this.pendingKeys = keys;
               this.pendingIndex = 0;
               this.building = new ArrayList<>();
               this.collectStep(keys.length);
               return;
            }

            this.pendingKeys = keys;
            this.pendingIndex = 0;
            this.building = new ArrayList<>();
            this.perTick = Math.max(1, (keys.length + this.updateInterval.get() - 1) / Math.max(1, this.updateInterval.get()));
         }

         this.collectStep(this.perTick);
      } catch (Exception e) {
         ParityHost.LOG.error("LightFinder failed to read light data", e);
         this.litBlocks = List.of();
         this.pendingKeys = null;
         this.building = null;
         this.timer = this.updateInterval.get();
      }
   }

   private Long2ObjectMap<ChunkNibbleArray> arrays() {
      if (mc.world.getLightingProvider().get(LightType.BLOCK) instanceof ChunkLightProvider<?, ?> provider) {
         ChunkToNibbleArrayMap<? extends ChunkToNibbleArrayMap<?>> storage = (ChunkToNibbleArrayMap<? extends ChunkToNibbleArrayMap<?>>)((LightStorageAccessor)((ChunkLightProviderAccessor)provider)
               .cinder$getLightStorage())
            .cinder$getStorage();
         return ((ChunkToNibbleArrayMapAccessor)storage).cinder$getArrays();
      } else {
         return null;
      }
   }

   private void collectStep(int count) {
      Long2ObjectMap<ChunkNibbleArray> arrays = this.arrays();
      int playerChunkX = mc.player.getChunkPos().x;
      int playerChunkZ = mc.player.getChunkPos().z;
      int chunkRange = this.range.get();
      int yLimit = this.maxY.get();
      int min = this.minLight.get();
      int limit = this.maxBlocks.get();
      List<LightFinder.LitBlock> result = this.building;
      int end = Math.min(this.pendingKeys.length, this.pendingIndex + count);
      boolean full = false;

      label77:
      while (this.pendingIndex < end && !full && arrays != null) {
         long key = this.pendingKeys[this.pendingIndex++];
         ChunkNibbleArray array = (ChunkNibbleArray)arrays.get(key);
         if (array != null && !array.isArrayUninitialized()) {
            ChunkSectionPos section = ChunkSectionPos.from(key);
            if (mc.world.isChunkLoaded(section.getSectionX(), section.getSectionZ()) && section.getMinY() < yLimit
               && Math.abs(section.getSectionX() - playerChunkX) <= chunkRange
               && Math.abs(section.getSectionZ() - playerChunkZ) <= chunkRange) {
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
         this.litBlocks = arrays == null ? List.of() : result;
         this.pendingKeys = null;
         this.building = null;
      }
   }

   @Override
   public void onRender(Render3D renderer) {
      Color dim = this.dimColor.get();
      Color bright = this.brightColor.get();
      Color[] palette = new Color[16];

      for (int level = 1; level < 16; level++) {
         palette[level] = dim.lerp(bright, (level - 1) / 14.0);
      }

      for (LightFinder.LitBlock block : this.litBlocks) {
         if (mc.world == null || !mc.world.isChunkLoaded(block.x >> 4, block.z >> 4)) continue;
         Color color = palette[Math.max(1, Math.min(15, block.level))];
         renderer.box(block.x, block.y, block.z, block.x + 1, block.y + 1, block.z + 1, color, color, this.shapeMode.get());
      }
   }

   private record LitBlock(int x, int y, int z, int level) {
   }
}
