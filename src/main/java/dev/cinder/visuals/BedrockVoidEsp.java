package dev.cinder.visuals;

import dev.cinder.basefinding.setting.ProfileColor;

import dev.cinder.basefinding.render.Color;
import dev.cinder.basefinding.render.Render3D;
import dev.cinder.basefinding.render.ShapeMode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

public final class BedrockVoidEsp extends VisualModule {
   public boolean onlyVoid = true;
   public boolean netherRoof = false;
   public PassiveChunkDetector.ShapeMode shapeMode = PassiveChunkDetector.ShapeMode.Both;
   private final ProfileColor holeColor = new ProfileColor("Color", "Color of detected bedrock holes.", 0x8CA05AFF);
   public int color = 0xA05AFF;
   public int opacity = 140;
   public boolean beam = true;
   public int beamHeight = 80;
   public boolean throughWalls = true;
   public boolean tracers = false;
   public boolean notify = true;
   private final Map<BlockPos, Long> holes = new HashMap<>();
   private final ArrayDeque<ChunkPos> queue = new ArrayDeque<>();
   private int perTick = 16;
   private int ticks;
   private int pendingAlerts;
   private BlockPos pendingPos;
   private boolean initialized;
   private boolean previousOnlyVoid;
   private boolean previousNetherRoof;

   public int detectionCount() { String info = dev.cinder.basefinding.parity.compat.LegacyBridge.info(id()); if (info == null) return 0; try { return Integer.parseInt(info); } catch (NumberFormatException ignored) { return 0; } }

   @Override public String id() { return "bedrock_void_esp"; }

   @Override public void clear() {
      holes.clear();
      queue.clear();
      perTick = 16;
      ticks = 0;
      pendingAlerts = 0;
      pendingPos = null;
      initialized = false;
   }

   private void onEnable(MinecraftClient mc) {
      this.holes.clear();
      this.queue.clear();
      this.ticks = 0;

      for (WorldChunk chunk : loadedChunks(mc)) {
         this.scan(mc, chunk, false);
      }
   }

   public void onChunkLoad(MinecraftClient mc, int x, int z) {
      if (enabled() && initialized && loadedChunk(mc, x, z) instanceof WorldChunk chunk) this.scan(mc, chunk, true);
   }

   public void onBlockUpdate(MinecraftClient mc, BlockPos pos, BlockState newState) {
      if (enabled() && initialized && this.watched(mc, pos.getY())) {
         if (this.isHole(newState)) {
            this.found(mc, pos.toImmutable(), true);
         } else {
            this.holes.remove(pos);
         }
      }
   }

   private boolean scannable(MinecraftClient mc) {
      return mc.world != null && mc.world.getRegistryKey() != World.END;
   }

   private int floorY(MinecraftClient mc) {
      return mc.world.getBottomY();
   }

   private int roofY(MinecraftClient mc) {
      return mc.world.getDimension().logicalHeight() - 1;
   }

   private boolean roofActive(MinecraftClient mc) {
      return this.netherRoof && mc.world.getRegistryKey() == World.NETHER;
   }

   private boolean watched(MinecraftClient mc, int y) {
      return !this.scannable(mc) ? false : y == this.floorY(mc) || this.roofActive(mc) && y == this.roofY(mc);
   }

   private boolean isHole(BlockState state) {
      if (state.isOf(Blocks.BEDROCK)) {
         return false;
      } else {
         return !this.onlyVoid ? true : state.isAir() || state.isReplaceable();
      }
   }

   private void scan(MinecraftClient mc, WorldChunk chunk, boolean alert) {
      if (this.scannable(mc)) {
         this.scanLayer(mc, chunk, this.floorY(mc), alert);
         if (this.roofActive(mc)) {
            this.scanLayer(mc, chunk, this.roofY(mc), alert);
         }
      }
   }

   private void scanLayer(MinecraftClient mc, WorldChunk chunk, int y, boolean alert) {
      int index = chunk.getSectionIndex(y);
      if (index >= 0 && index < chunk.getSectionArray().length) {
         ChunkSection section = chunk.getSectionArray()[index];
         ChunkPos chunkPos = chunk.getPos();
         BlockPos.Mutable pos = new BlockPos.Mutable();
         if (section != null && !section.isEmpty()) {
            for (int x = 0; x < 16; x++) {
               for (int z = 0; z < 16; z++) {
                  pos.set(chunkPos.getStartX() + x, y, chunkPos.getStartZ() + z);
                  if (this.isHole(chunk.getBlockState(pos))) {
                     this.found(mc, pos.toImmutable(), alert);
                  } else {
                     this.holes.remove(pos);
                  }
               }
            }
         } else {
            for (int x = 0; x < 16; x++) {
               for (int z = 0; z < 16; z++) {
                  this.holes.remove(pos.set(chunkPos.getStartX() + x, y, chunkPos.getStartZ() + z));
               }
            }
         }
      }
   }

   private void found(MinecraftClient mc, BlockPos pos, boolean alert) {
      if (this.holes.putIfAbsent(pos, System.currentTimeMillis()) == null && alert && this.notify) {
         this.pendingAlerts++;
         if (this.pendingPos == null
            || mc.player != null && mc.player.squaredDistanceTo(pos.toCenterPos()) < mc.player.squaredDistanceTo(this.pendingPos.toCenterPos())) {
            this.pendingPos = pos;
         }
      }
   }

   private void flushAlerts(MinecraftClient mc) {
      if (this.pendingAlerts != 0 && this.pendingPos != null) {
         if (this.pendingAlerts == 1) {
            info(mc, "Bedrock hole found at %d, %d, %d", this.pendingPos.getX(), this.pendingPos.getY(), this.pendingPos.getZ());
         } else {
            info(mc,
               "%d bedrock holes found, closest at %d, %d, %d",
               this.pendingAlerts,
               this.pendingPos.getX(),
               this.pendingPos.getY(),
               this.pendingPos.getZ()
            );
         }

         this.pendingAlerts = 0;
         this.pendingPos = null;
      }
   }

   public void update(MinecraftClient mc) {
      if (!enabled() || mc.player == null || mc.world == null) return;
      if (!initialized || previousOnlyVoid != onlyVoid || previousNetherRoof != netherRoof) {
         onEnable(mc);
         initialized = true;
         previousOnlyVoid = onlyVoid;
         previousNetherRoof = netherRoof;
      }
      if (this.ticks % 60 == 0) {
         this.flushAlerts(mc);
      }

      this.ticks++;
      if (mc.player != null && mc.world != null) {
         if (this.queue.isEmpty() && this.ticks % 200 == 0) {
            for (WorldChunk chunk : loadedChunks(mc)) {
               this.queue.add(chunk.getPos());
            }

            this.perTick = Math.max(16, (this.queue.size() + 37) / 38);
         }

         for (int i = 0; i < this.perTick && !this.queue.isEmpty(); i++) {
            ChunkPos pos = this.queue.poll();
            if (loadedChunk(mc, pos.x, pos.z) instanceof WorldChunk chunk) {
               this.scan(mc, chunk, true);
            }
         }

         if (this.ticks % 40 == 0) {
            ChunkPos center = mc.player.getChunkPos();
            int range = mc.options.getClampedViewDistance() + 2;
            Iterator<BlockPos> it = this.holes.keySet().iterator();

            while (it.hasNext()) {
               BlockPos pos = it.next();
               if (Math.abs((pos.getX() >> 4) - center.x) > range || Math.abs((pos.getZ() >> 4) - center.z) > range) {
                  it.remove();
               } else if (!this.watched(mc, pos.getY())) {
                  it.remove();
               }
            }
         }
      }
   }

   private static Object loadedChunk(MinecraftClient mc, int x, int z) {
      return mc.world == null ? null : mc.world.getChunkManager().getChunk(x, z, ChunkStatus.FULL, false);
   }

   static List<WorldChunk> loadedChunks(MinecraftClient mc) {
      List<WorldChunk> chunks = new ArrayList<>();
      ChunkPos center = mc.player.getChunkPos();
      int radius = mc.options.getClampedViewDistance() + 2;
      for (int x = center.x - radius; x <= center.x + radius; x++) {
         for (int z = center.z - radius; z <= center.z + radius; z++) {
            if (loadedChunk(mc, x, z) instanceof WorldChunk chunk) chunks.add(chunk);
         }
      }
      return chunks;
   }

   private static void info(MinecraftClient mc, String format, Object... args) {
      if (mc.player != null) mc.player.sendMessage(Text.literal("[Cinder Client] " + format.formatted(args)), false);
   }

   public void renderOriginal(Render3D renderer) {
      if (!this.holes.isEmpty() && MinecraftClient.getInstance().world != null) {
         long now = System.currentTimeMillis();
         renderer.setDepthTest(!this.throughWalls);
         Color base = holeColor.read(color, opacity);
         Set<Long> beamed = new HashSet<>();

         for (Map.Entry<BlockPos, Long> entry : this.holes.entrySet()) {
            BlockPos pos = entry.getKey();
            double appear = Math.min(1.0, (now - entry.getValue()) / 700.0);
            appear = 1.0 - Math.pow(1.0 - appear, 3.0);
            Color shown = base.scaleAlpha(appear);
            renderer.box(
               pos.getX(),
               pos.getY(),
               pos.getZ(),
               pos.getX() + 1,
               pos.getY() + 1,
               pos.getZ() + 1,
               shown,
               base.withAlpha(255).scaleAlpha(appear),
               ShapeMode.valueOf(shapeMode.name())
            );
            double cx = pos.getX() + 0.5;
            double cz = pos.getZ() + 0.5;
            if (this.beam && beamed.add((long)(pos.getX() >> 3) << 32 ^ pos.getZ() >> 3 & 4294967295L ^ (long)pos.getY() << 58)) {
               double phase = (pos.getX() * 0.37 + pos.getZ() * 0.61) % (Math.PI * 2);
               double wave = 0.5 + 0.5 * Math.sin(now / 1000.0 * Math.PI * 2.0 / 2.4 + phase);
               double bottom = pos.getY() + 1;
               double top = bottom + this.beamHeight * appear;
               renderer.beam(cx, cz, bottom, top, 0.2 * (0.9 + 0.1 * wave), base.withAlpha(255).scaleAlpha(appear), 0.75 + 0.25 * wave);
            }

            if (this.tracers) {
               renderer.tracer(cx, pos.getY() + 0.5, cz, base.withAlpha(255).scaleAlpha(0.8 * appear));
            }
         }

         renderer.setDepthTest(false);
      }
   }

}
