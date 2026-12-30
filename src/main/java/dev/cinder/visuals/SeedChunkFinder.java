package dev.cinder.visuals;

import dev.cinder.basefinding.setting.ProfileColor;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;
import java.util.concurrent.ConcurrentHashMap;
import dev.cinder.fabric.ui.CinderNotifications;
import net.minecraft.block.Blocks;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.RandomSplitter;
import net.minecraft.util.math.random.Xoroshiro128PlusPlusRandom;
import net.minecraft.world.World;
import java.util.Set;

/** Adapted from Violet's dev.sober.modules.SeedChunkFinder (GPL-3.0-only). */
public final class SeedChunkFinder extends VisualModule {
   public PassiveChunkDetector.ShapeMode shapeMode = PassiveChunkDetector.ShapeMode.Both;
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final ChunkScanner scanner = new ChunkScanner("SeedChunkFinder", this::analyzeChunk);
   private boolean started;
   public String seed = "";
   public boolean notify = true;
   private final ProfileColor markerColor = new ProfileColor("Color", "Color of suspicious chunks.", 0x9600FF00);
   public int color = 0x00FF00, renderY = 63; public int colorAlpha = 150;
   private volatile RandomSplitter deepslateRandom;
   private final Set<ChunkPos> suspiciousChunks = ConcurrentHashMap.newKeySet();

   @Override public String id() { return "seed_chunk_finder"; }

   public void update() {
      if (enabled() && !started) onEnable();
   }

   private void onEnable() {
      long worldSeed;
      try {
         worldSeed = Long.parseLong(this.seed.trim());
      } catch (NumberFormatException e) {
         CinderNotifications.push("Seed Chunk Finder", "Set a valid numeric server seed first.", CinderNotifications.Type.WARNING);
         this.setEnabled(false);
         return;
      }

      this.deepslateRandom = new Xoroshiro128PlusPlusRandom(worldSeed).nextSplitter().split("minecraft:deepslate").nextSplitter();
      this.suspiciousChunks.clear();
      this.scanner.start();
      started = true;
      if (mc.world != null) {
         this.scanner.submitLoaded();
      }
   }

   @Override public void clear() {
      this.scanner.stop();
      started = false;
      this.suspiciousChunks.clear();
   }

   public void onChunkLoad(WorldChunk chunk) {
      if (enabled()) this.scanner.submit(chunk);
   }

   private boolean shouldBeDeepslate(int x, int y, int z) {
      if (y <= 0) {
         return true;
      }

      if (y >= 8) {
         return false;
      }

      double chance = 1.0 - y / 8.0;
      return this.deepslateRandom.split(x, y, z).nextFloat() < chance;
   }

   private void analyzeChunk(WorldChunk chunk) {
      if (this.enabled() && mc.world != null && chunk.getWorld() == mc.world && mc.world.getRegistryKey() == World.OVERWORLD) {
         ChunkPos chunkPos = chunk.getPos();
         BlockPos.Mutable pos = new BlockPos.Mutable();

         for (int x = chunkPos.getStartX(); x < chunkPos.getStartX() + 16; x++) {
            for (int z = chunkPos.getStartZ(); z < chunkPos.getStartZ() + 16; z++) {
               for (int y = 1; y < 8; y++) {
                  pos.set(x, y, z);
                  if (chunk.getBlockState(pos).isOf(Blocks.DEEPSLATE) && !this.shouldBeDeepslate(x, y, z)) {
                     this.scanner.publish(() -> {
                     if (this.suspiciousChunks.add(chunkPos) && this.notify) {
                        this.info("Suspicious chunk at X: %d Z: %d", chunkPos.getStartX(), chunkPos.getStartZ());
                     }
                     });

                     return;
                  }
               }
            }
         }
      }
   }

   public void renderOriginal(dev.cinder.basefinding.render.Render3D renderer) {
      if (mc.world != null) {
         this.suspiciousChunks.removeIf(p -> !mc.world.getChunkManager().isChunkLoaded(p.x, p.z));
         double y = this.renderY;

         var marker = markerColor.read(color, 150);
         for (ChunkPos pos : this.suspiciousChunks) {
            renderer.box(
               pos.getStartX(),
               y,
               pos.getStartZ(),
               pos.getStartX() + 16,
               y + 0.1,
               pos.getStartZ() + 16,
               marker,
               marker,
               dev.cinder.basefinding.render.ShapeMode.valueOf(this.shapeMode.name())
            );
         }
      }
   }
   private void info(String format, Object... args) {
      var world = mc.world;
      mc.execute(() -> {
         if (enabled() && mc.world == world && mc.player != null)
            mc.player.sendMessage(Text.literal("[Cinder Client] " + format.formatted(args)), false);
      });
   }

}
