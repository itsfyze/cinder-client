package dev.cinder.basefinding;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.*;
import net.minecraft.block.BlockState;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.LongPredicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BlockLayerScanner {
   private static final Logger LOGGER = LoggerFactory.getLogger("Cinder");
   private static final Object OWNER = new Object();
   private static final BlockLayerScanner.Consumer[] NONE = new BlockLayerScanner.Consumer[0];
   private static final List<BlockLayerScanner.Consumer> consumers = new ArrayList<>();
   private static BlockLayerScanner.Consumer[] snapshot = NONE;
   private static final long MIN_SLICE_NANOS = 1500000L;
   private static final int STEP_BLOCKS = 1024;
   private static final ArrayDeque<Long> queue = new ArrayDeque<>();
   private static final Set<Long> queued = new HashSet<>();
   private static volatile boolean resetPending;
   private static BlockLayerScanner.ScanCursor scanning;
   private static ClientWorld scanLevel;
   private static BlockLayerScanner.ScanBatch deliveryBatch;

   static BlockLayerScanner.ScanBatch deliveryBatch() {
      return deliveryBatch;
   }

   private BlockLayerScanner() {
   }

   public static void chunkLoaded(int x, int z) {
      enqueue(ChunkPos.toLong(x, z));
   }

   private static WorldChunk loaded(ClientWorld world, int x, int z) {
      return world.getChunkManager().getChunk(x, z, ChunkStatus.FULL, false);
   }
   public static void register(BlockLayerScanner.Consumer consumer) {
      if (!consumers.contains(consumer)) {
         consumers.add(consumer);
         snapshot = consumers.toArray(NONE);
         restartScan();
         queueLoadedChunks();
      }
   }

   public static void unregister(BlockLayerScanner.Consumer consumer) {
      consumers.remove(consumer);
      snapshot = consumers.toArray(NONE);
      restartScan();
      if (consumers.isEmpty()) {
         queue.clear();
         queued.clear();
      }
   }

   public static int pending() {
      return queue.size() + (scanning == null ? 0 : 1);
   }

   public static void rescan() {
      restartScan();
      queueLoadedChunks();
   }

   private static void restartScan() {
      if (scanning != null) {
         long key = scanning.chunk.getPos().toLong();
         scanning.batch.finished = true;
         scanning = null;
         enqueue(key);
      }
   }

   private static void queueLoadedChunks() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null && mc.player != null) {
         int cx = mc.player.getBlockX() >> 4;
         int cz = mc.player.getBlockZ() >> 4;
         int radius = mc.options.getClampedViewDistance() + 1;
         List<long[]> loaded = new ArrayList<>();

         for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
               if (mc.world.getChunkManager().isChunkLoaded(x, z)) {
                  int dx = x - cx;
                  int dz = z - cz;
                  loaded.add(new long[]{ChunkPos.toLong(x, z), dx * dx + dz * dz});
               }
            }
         }

         loaded.sort(Comparator.comparingLong(a -> a[1]));

         for (long[] entry : loaded) {
            enqueue(entry[0]);
         }
      }
   }

   private static void enqueue(long chunkKey) {
      if (!consumers.isEmpty() && queued.add(chunkKey)) {
         queue.add(chunkKey);
      }
   }

   public static void tick(MinecraftClient mc, long budgetDeadline) {
      if (scanLevel != mc.world) {
         if (scanning != null) {
            scanning.batch.finished = true;
         }

         scanning = null;
         scanLevel = mc.world;
         resetPending = true;
      }

      if (resetPending) {
         resetPending = false;
         queue.clear();
         queued.clear();
         if (scanning != null) {
            scanning.batch.finished = true;
         }

         scanning = null;

         for (BlockLayerScanner.Consumer consumer : snapshot) {
            call(consumer, BlockLayerScanner.Consumer::reset);
         }

         queueLoadedChunks();
      }

      if (mc.world != null && !consumers.isEmpty()) {
         if (dev.cinder.fabric.effects.FabricVisualRuntime.fpsOptimizer() != null && dev.cinder.fabric.effects.FabricVisualRuntime.fpsOptimizer().optimizing()) {
            tickIncremental(mc, budgetDeadline);
         } else {
            restartScan();
            long deadline = System.nanoTime() + 1500000L;

            Long key;
            while ((key = nearest(mc)) != null) {
               queued.remove(key);
               WorldChunk chunk = loaded(mc.world, ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key));
               if (chunk != null) {
                  scan(mc, chunk);
               }

               if (System.nanoTime() >= deadline) {
                  break;
               }
            }
         }
      }
   }

   private static Long nearest(MinecraftClient mc) {
      if (queue.isEmpty()) {
         return null;
      }

      if (mc.player == null) {
         return queue.poll();
      }

      int cx = mc.player.getBlockX() >> 4;
      int cz = mc.player.getBlockZ() >> 4;
      Long best = null;
      long bestDistance = Long.MAX_VALUE;

      for (Long key : queue) {
         long dx = ChunkPos.getPackedX(key) - cx;
         long dz = ChunkPos.getPackedZ(key) - cz;
         long distance = dx * dx + dz * dz;
         if (distance < bestDistance) {
            bestDistance = distance;
            best = key;
            if (distance == 0L) {
               break;
            }
         }
      }

      queue.remove(best);
      return best;
   }

   private static void tickIncremental(MinecraftClient mc, long budgetDeadline) {
      long started = System.nanoTime();
      long deadline = Math.max(budgetDeadline == Long.MAX_VALUE ? started + 1500000L : budgetDeadline, started + 1500000L);
      if (started < deadline) {
         try {
            while (System.nanoTime() < deadline) {
               if (scanning == null) {
                  Long key = nearest(mc);
                  if (key == null) {
                     break;
                  }

                  queued.remove(key);
                  WorldChunk chunk = loaded(mc.world, ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key));
                  if (chunk == null) {
                     continue;
                  }

                  scanning = new BlockLayerScanner.ScanCursor(chunk, mc.world.getBottomY() >> 4, snapshot);
               }

               BlockLayerScanner.ScanCursor cursor = scanning;
               if (loaded(mc.world, cursor.chunk.getPos().x, cursor.chunk.getPos().z) != cursor.chunk) {
                  cursor.batch.finished = true;
                  scanning = null;
               } else {
                  boolean complete = cursor.step();
                  if (scanning == cursor && complete) {
                     scanning = null;
                     finishScan(cursor.chunk);
                  }
               }
            }
         } finally {
            // Cinder accounts for elapsed scan time in its existing scheduler.
         }
      }
   }

   private static void scan(MinecraftClient mc, WorldChunk chunk) {
      int minX = chunk.getPos().getStartX();
      int minZ = chunk.getPos().getStartZ();
      int minSection = mc.world.getBottomY() >> 4;
      ChunkSection[] sections = chunk.getSectionArray();
      List<BlockLayerScanner.Consumer> interested = new ArrayList<>(consumers.size());

      for (int si = 0; si < sections.length; si++) {
         ChunkSection section = sections[si];
         if (section != null && !section.isEmpty()) {
            interested.clear();

            for (BlockLayerScanner.Consumer consumer : consumers) {
               if (section.getBlockStateContainer().hasAny(consumer::wants)) {
                  interested.add(consumer);
               }
            }

            if (!interested.isEmpty()) {
               int baseY = minSection + si << 4;

               for (int x = 0; x < 16; x++) {
                  for (int z = 0; z < 16; z++) {
                     for (int y = 0; y < 16; y++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (!state.isAir()) {
                           long pos = BlockPos.asLong(minX + x, baseY + y, minZ + z);

                           for (BlockLayerScanner.Consumer consumerx : interested) {
                              if (consumerx.wants(state)) {
                                 found(consumerx, pos, state);
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      finishScan(chunk);
   }

   private static void finishScan(WorldChunk chunk) {
      long chunkKey = chunk.getPos().toLong();
      BlockPos.Mutable probe = new BlockPos.Mutable();

      for (BlockLayerScanner.Consumer consumer : snapshot) {
         call(consumer, c -> c.chunkScanned(chunkKey, pos -> {
            BlockState state = chunk.getBlockState(probe.set(pos));
            return !state.isAir() && c.wants(state);
         }));
      }
   }

   public static void onBlockUpdate(BlockPos at, BlockState state) {
      BlockLayerScanner.Consumer[] current = snapshot;
      if (current.length != 0) {
         long pos = at.asLong();

         BlockLayerScanner.ScanBatch previous = deliveryBatch;
         deliveryBatch = null;

         try {
            for (BlockLayerScanner.Consumer consumer : current) {
               if (!state.isAir() && consumer.wants(state)) {
                  found(consumer, pos, state);
               } else {
                  removed(consumer, pos);
               }
            }
         } finally {
            deliveryBatch = previous;
         }
      }
   }

   private static void found(BlockLayerScanner.Consumer consumer, long pos, BlockState state) {
      try {
         consumer.found(pos, state);
      } catch (RuntimeException var5) {
         drop(consumer, var5);
      }
   }

   private static void removed(BlockLayerScanner.Consumer consumer, long pos) {
      try {
         consumer.removed(pos);
      } catch (RuntimeException var4) {
         drop(consumer, var4);
      }
   }

   private static void call(BlockLayerScanner.Consumer consumer, java.util.function.Consumer<BlockLayerScanner.Consumer> action) {
      try {
         action.accept(consumer);
      } catch (RuntimeException var3) {
         drop(consumer, var3);
      }
   }

   private static void drop(BlockLayerScanner.Consumer consumer, RuntimeException e) {
      LOGGER.error("[Cinder] Chunk scan consumer {} failed; disabling it", consumer.getClass().getSimpleName(), e);
      consumers.remove(consumer);
      snapshot = consumers.toArray(NONE);
      restartScan();
   }

   public interface Consumer {
      boolean wants(BlockState var1);

      void found(long var1, BlockState var3);

      void removed(long var1);

      void reset();

      default void chunkScanned(long chunkKey, LongPredicate stillThere) {
      }
   }

   static final class ScanBatch {
      boolean finished;
   }

   private static final class ScanCursor {
      final WorldChunk chunk;
      final int minSection;
      final BlockLayerScanner.Consumer[] listeners;
      final BlockLayerScanner.ScanBatch batch = new BlockLayerScanner.ScanBatch();
      final List<BlockLayerScanner.Consumer> interested = new ArrayList<>();
      int sectionIndex;
      int blockIndex;
      BlockState lastState;
      int lastMask;

      ScanCursor(WorldChunk chunk, int minSection, BlockLayerScanner.Consumer[] listeners) {
         this.chunk = chunk;
         this.minSection = minSection;
         this.listeners = listeners;
      }

      boolean step() {
         if (this.batch.finished) {
            return true;
         }

         BlockLayerScanner.ScanBatch previous = BlockLayerScanner.deliveryBatch;
         BlockLayerScanner.deliveryBatch = this.batch;

         boolean var3;
         try {
            boolean complete = this.stepBlocks();
            if (complete) {
               this.batch.finished = true;
            }

            var3 = complete;
         } finally {
            BlockLayerScanner.deliveryBatch = previous;
         }

         return var3;
      }

      private boolean stepBlocks() {
         ChunkSection[] sections = this.chunk.getSectionArray();
         if (this.sectionIndex >= sections.length) {
            return true;
         }

         ChunkSection section = sections[this.sectionIndex];
         if (this.blockIndex == 0) {
            this.lastState = null;
            this.lastMask = 0;
            this.interested.clear();
            if (section != null && !section.isEmpty()) {
               for (BlockLayerScanner.Consumer consumer : this.listeners) {
                  if (BlockLayerScanner.consumers.contains(consumer) && section.getBlockStateContainer().hasAny(consumer::wants)) {
                     this.interested.add(consumer);
                  }
               }
            }

            if (this.interested.isEmpty()) {
               this.sectionIndex++;
               return this.sectionIndex >= sections.length;
            }
         }

         int end = Math.min(4096, this.blockIndex + 1024);
         int minX = this.chunk.getPos().getStartX();
         int minZ = this.chunk.getPos().getStartZ();
         int baseY = this.minSection + this.sectionIndex << 4;
         int count = this.interested.size();

         while (this.blockIndex < end && !this.batch.finished) {
            int index = this.blockIndex++;
            int x = index >> 8;
            int z = index >> 4 & 15;
            int y = index & 15;
            BlockState state = section.getBlockState(x, y, z);
            if (state != this.lastState) {
               this.lastState = state;
               this.lastMask = 0;
               if (!state.isAir()) {
                  for (int i = 0; i < count && i < 31; i++) {
                     if (this.interested.get(i).wants(state)) {
                        this.lastMask |= 1 << i;
                     }
                  }
               }
            }

            if (this.lastMask != 0) {
               long pos = BlockPos.asLong(minX + x, baseY + y, minZ + z);

               for (int i = 0; i < count && i < 31; i++) {
                  if ((this.lastMask & 1 << i) != 0) {
                     BlockLayerScanner.found(this.interested.get(i), pos, state);
                  }
               }
            }
         }

         if (this.blockIndex == 4096) {
            this.blockIndex = 0;
            this.sectionIndex++;
         }

         return this.sectionIndex >= sections.length;
      }
   }
}
