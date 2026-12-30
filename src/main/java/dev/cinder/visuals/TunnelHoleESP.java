package dev.cinder.visuals;

import dev.cinder.basefinding.setting.ProfileColor;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

/** Adapted from Violet's dev.sober.modules.TunnelHoleESP (GPL-3.0-only). */
public final class TunnelHoleESP extends VisualModule {
   public PassiveChunkDetector.ShapeMode shapeMode = PassiveChunkDetector.ShapeMode.Both;
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final ChunkScanner scanner = new ChunkScanner("TunnelHoleESP", this::scanChunk);
   private boolean started;
   public int minDepth = 4;
   public boolean holes1x1 = true, holes3x1 = true;
   private final ProfileColor singleColor = new ProfileColor("1x1 Color", "Color of 1x1 shafts.", 0x96FF0000);
   private final ProfileColor tripleColor = new ProfileColor("3x1 Color", "Color of 3x1 shafts.", 0x96FFA500);
   public int color1x1 = 0xFF0000, color3x1 = 0xFFA500; public int color1x1Alpha = 150, color3x1Alpha = 150;
   private int ticks, scanSettings;
   private final Map<ChunkPos, List<Shafts.Shaft>> holes = new ConcurrentHashMap<>();

   @Override public String id() { return "tunnel_hole_esp"; }

   public void update() {
      if (!enabled()) return;
      int settings = minDepth * 4 + (holes1x1 ? 1 : 0) + (holes3x1 ? 2 : 0);
      if (!started || scanSettings != settings) {
         scanSettings = settings;
         onEnable();
      }
      onTick();
   }

   private void onEnable() {
      this.holes.clear();
      this.scanner.start();
      started = true;
      if (mc.world != null) {
         this.scanner.submitLoaded();
      }
   }

   @Override public void clear() {
      this.scanner.stop();
      started = false;
      this.holes.clear();
   }

   public void onChunkLoad(WorldChunk chunk) {
      if (enabled()) this.scanner.submit(chunk);
   }

   public void onTick() {
      if (++this.ticks % 100 == 0 && mc.player != null && mc.world != null) {
         ChunkPos here = mc.player.getChunkPos();
         int keep = mc.options.getClampedViewDistance() + 2;
         this.holes
            .keySet()
            .removeIf(
               p -> (Math.abs(p.x - here.x) > keep || Math.abs(p.z - here.z) > keep)
                  && !mc.world.getChunkManager().isChunkLoaded(p.x, p.z)
            );
      }
   }

   private void scanChunk(WorldChunk chunk) {
      if (mc.world != null && this.enabled() && chunk.getWorld() == mc.world) {
         ChunkPos chunkPos = chunk.getPos();
         List<Shafts.Shaft> found = Shafts.find(mc.world, chunkPos, this.minDepth, this.holes1x1, this.holes3x1);
          this.scanner.publish(() -> {
             if (found.isEmpty()) this.holes.remove(chunkPos);
             else this.holes.put(chunkPos, List.copyOf(found));
          });
      }
   }

   public void renderOriginal(dev.cinder.basefinding.render.Render3D renderer) {
      if (mc.world != null && mc.player != null) {
         int playerChunkX = mc.player.getBlockX() >> 4;
         int playerChunkZ = mc.player.getBlockZ() >> 4;
         int viewDistance = mc.options.getClampedViewDistance();

         var single = singleColor.read(color1x1, 150);
         var triple = tripleColor.read(color3x1, 150);
         for (Entry<ChunkPos, List<Shafts.Shaft>> entry : this.holes.entrySet()) {
            ChunkPos pos = entry.getKey();
            if (Math.abs(pos.x - playerChunkX) <= viewDistance && Math.abs(pos.z - playerChunkZ) <= viewDistance) {
               for (Shafts.Shaft hole : entry.getValue()) {
                  var color = hole.shape() == Shafts.Shape.ONE ? single : triple;
                  renderer.box(
                     hole.x(),
                     hole.minY(),
                     hole.z(),
                     hole.x() + hole.shape().sizeX,
                     hole.maxY(),
                     hole.z() + hole.shape().sizeZ,
                     color,
                     color,
                     dev.cinder.basefinding.render.ShapeMode.valueOf(this.shapeMode.name())
                  );
               }
            }
         }
      }
   }
}
