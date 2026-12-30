package dev.cinder.basefinding.parity.util;

import java.util.*;
import java.util.function.Consumer;
import dev.cinder.basefinding.parity.modules.FpsBooster;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/** Live-world observations are confined to the client thread. Only coordinate keys are queued. */
public class ChunkScanner {
   private static final int MAX_PENDING = 8192;
   private static final int MAX_SCANS_PER_CONSUMER = 8;
   private static final int MAX_RETRY_KEYS_PER_TURN = 256;
   private static final long NORMAL_SLICE_NANOS = 2_000_000L;
   private static final long MAX_TICK_NANOS = 8_000_000L;
   private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Cinder chunk scheduler");
   private static final List<ChunkScanner> ACTIVE = new ArrayList<>();
   private static int next;
   private final String name;
   private final Consumer<WorldChunk> task;
   private final int margin;
   private final LinkedHashSet<Long> pending = new LinkedHashSet<>();
   private ClientWorld world;
   private boolean running, saturated, failed, retryRequested;
   private int retryRing, retryEdge, retryRadius, retryX, retryZ;
   private boolean retryActive;

   public ChunkScanner(String name, Consumer<WorldChunk> task) { this(name, task, 2); }
   public ChunkScanner(String name, Consumer<WorldChunk> task, int margin) {
      this.name = name; this.task = task; this.margin = margin;
   }
   private static boolean clientThread() { return MinecraftClient.getInstance().isOnThread(); }
   public void start() {
      if (!clientThread()) throw new IllegalStateException("Chunk scheduler must start on the client thread");
      stop();
      world = MinecraftClient.getInstance().world;
      if (world != null) ACTIVE.add(this);
   }
   public void stop() {
      if (!clientThread()) throw new IllegalStateException("Chunk scheduler must stop on the client thread");
      ACTIVE.remove(this);
      world = null;
      pending.clear();
      running = saturated = failed = retryRequested = retryActive = false;
   }
   public static void stopAll() {
      for (var scanner : List.copyOf(ACTIVE)) scanner.stop();
      next = 0;
   }
   public void submit(WorldChunk chunk) {
      if (!clientThread() || chunk == null || chunk.getWorld() != world) return;
      submitKey(chunk.getPos().toLong());
   }
   public void submitKey(long key) {
      if (!clientThread() || world == null || world != MinecraftClient.getInstance().world) return;
      if (pending.contains(key)) return;
      if (pending.size() >= MAX_PENDING) {
         retryRequested = true;
         if (!saturated) { saturated = true; LOG.warn("Chunk scheduler {} saturated; retrying loaded observations", name); }
         return;
      }
      pending.add(key);
   }
   public void submitLoaded() {
      if (clientThread() && world != null && world == MinecraftClient.getInstance().world) retryRequested = true;
   }
   private boolean step(MinecraftClient mc) {
      if (world == null || world != mc.world) { stop(); return false; }
      // Respawn/transition can temporarily remove the player without replacing the world.
      // Keep the session registered and resume only when the player is present.
      if (mc.player == null) return false;
      // Retry uses a single bounded cursor, not a second queue. Never retain world/chunk snapshots.
      if (!retryActive && retryRequested && pending.size() < MAX_PENDING) {
         retryRequested = false;
         retryActive = true; retryRing = retryEdge = 0;
         retryRadius = mc.options.getClampedViewDistance() + margin;
         var center = mc.player.getChunkPos(); retryX = center.x; retryZ = center.z;
      }
      if (retryActive) {
         int advanced = 0;
         while (retryRing <= retryRadius && pending.size() < MAX_PENDING && advanced++ < MAX_RETRY_KEYS_PER_TURN) {
            // Visit the same bounded square, center-out. Do not let its remote corner delay local results.
            int dx = 0, dz = 0;
            if (retryRing == 0) { retryRing = 1; retryEdge = 0; }
            else {
               int ring = retryRing, side = 2 * ring, edge = retryEdge++;
               if (edge < side) { dx = -ring + edge; dz = -ring; }
               else if (edge < 2 * side) { dx = ring; dz = -ring + edge - side; }
               else if (edge < 3 * side) { dx = ring - (edge - 2 * side); dz = ring; }
               else { dx = -ring; dz = ring - (edge - 3 * side); }
               if (retryEdge == 8 * ring) { retryRing++; retryEdge = 0; }
            }
            int x = retryX + dx, z = retryZ + dz;
            if (world.getChunkManager().getChunk(x, z, ChunkStatus.FULL, false) != null) pending.add(ChunkPos.toLong(x,z));
         }
         if (retryRing > retryRadius) { retryActive = false; saturated = false; }
      }
      if (pending.isEmpty()) return false;
      var it = pending.iterator();
      long key = it.next(); it.remove();
      WorldChunk live = world.getChunkManager().getChunk(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key), ChunkStatus.FULL, false);
      if (live != null) {
         running = true;
         try { task.accept(live); }
         catch (RuntimeException failure) {
            if (!failed) { failed = true; LOG.warn("Chunk scheduler {} observation failed", name, failure); }
         } finally { running = false; }
      }
      return true;
   }
   /** Called once per client tick. A single legacy observation is indivisible; budget is cooperative. */
   public static void tick(MinecraftClient mc) {
      if (!mc.isOnThread()) return;
      if (ACTIVE.isEmpty() || mc.player == null) return;
      long start = System.nanoTime();
      // Preserve a global safety ceiling while removing the old fixed eight-task bottleneck.
      // The existing optimizer budget is authoritative while enabled; otherwise allow bounded
      // independent consumer slices, approximating donor scheduling without live off-thread reads.
      long budget = FpsBooster.optimizationsEnabled()
          ? Math.clamp(FpsBooster.scanBudgetNanos(), 500_000L, MAX_TICK_NANOS)
          : Math.min(MAX_TICK_NANOS, NORMAL_SLICE_NANOS * ACTIVE.size());
      int maximum = MAX_SCANS_PER_CONSUMER * ACTIVE.size();
      int scans = 0, idle = 0;
      while (!ACTIVE.isEmpty() && scans < maximum && idle < ACTIVE.size()) {
         next = Math.floorMod(next, ACTIVE.size());
         ChunkScanner scanner = ACTIVE.get(next);
         boolean worked = scanner.step(mc);
         // stop() can remove the current entry. Advance only if it still occupies this slot.
         if (next < ACTIVE.size() && ACTIVE.get(next) == scanner) next++;
         if (worked) { scans++; idle = 0; } else idle++;
         if (System.nanoTime() - start >= budget) break;
      }
   }
   public void publish(Runnable result) {
      if (clientThread() && running && world != null && world == MinecraftClient.getInstance().world) result.run();
   }
   public static List<WorldChunk> loadedChunks() {
      var mc = MinecraftClient.getInstance();
      List<WorldChunk> result = new ArrayList<>();
      if (!mc.isOnThread() || mc.world == null || mc.player == null) return result;
      ChunkPos center = mc.player.getChunkPos();
      int radius = mc.options.getClampedViewDistance() + 2;
      for (int x = center.x - radius; x <= center.x + radius; x++)
         for (int z = center.z - radius; z <= center.z + radius; z++) {
            WorldChunk chunk = mc.world.getChunkManager().getChunk(x, z, ChunkStatus.FULL, false);
            if (chunk != null) result.add(chunk);
         }
      return result;
   }
}
