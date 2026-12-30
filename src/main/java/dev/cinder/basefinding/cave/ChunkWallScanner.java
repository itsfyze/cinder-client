package dev.cinder.basefinding.cave;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/** Copies palettes on the client thread, then builds grids and meshes on a single worker. */
public final class ChunkWallScanner {
    public static final int MAX_RANGE = 32;
    private static final int BATCH_PER_TICK = 6;
    private static final int REFRESH_SWEEP = 25;
    private static final int MESHES_PER_PASS = 18;

    // Only meshes are read during a pass. The client must join the pass before touching grids
    // or dirty keys. Reset swaps out the whole generation, including its seed generator.
    private static final class State {
        final Map<Long, WallMesher.ChunkMesh> meshes = new ConcurrentHashMap<>();
        final Map<Long, byte[]> grids = new HashMap<>();
        final Set<Long> dirty = new LinkedHashSet<>();
        final int bottom;
        final int top;
        final Supplier<SeedPreview> factory;
        SeedPreview preview;
        int topColor;
        int bottomColor;
        boolean fluids;

        State(int bottom, int top, Supplier<SeedPreview> factory) {
            this.bottom = bottom;
            this.top = top;
            this.factory = factory;
        }

        void put(long key, byte[] grid) {
            if (Arrays.equals(grids.get(key), grid)) return;
            grids.put(key, grid);
            dirty.add(key);
            refreshBorders(key);
        }

        void remove(long key) {
            if (grids.remove(key) == null) return;
            meshes.remove(key);
            dirty.remove(key);
            refreshBorders(key);
        }

        void refreshBorders(long key) {
            int x = ChunkPos.getPackedX(key);
            int z = ChunkPos.getPackedZ(key);
            dirtyIfPresent(ChunkPos.toLong(x + 1, z));
            dirtyIfPresent(ChunkPos.toLong(x - 1, z));
            dirtyIfPresent(ChunkPos.toLong(x, z + 1));
            dirtyIfPresent(ChunkPos.toLong(x, z - 1));
        }

        void dirtyIfPresent(long key) {
            if (grids.containsKey(key)) dirty.add(key);
        }
    }

    private final LinkedHashSet<Long> changed = new LinkedHashSet<>();
    private List<Long> sweep = List.of();
    private int centerChunkX;
    private int centerChunkZ;
    private int lastRange = -1;
    private int sweepCursor;
    private int refreshCursor;
    private int refreshTicks;
    private int retryTicks;
    private ClientWorld world;
    private OptionalLong seed = OptionalLong.empty();
    private State state = new State(0, -1, null);
    private ExecutorService worker;
    private CompletableFuture<Void> inFlight;

    public Map<Long, WallMesher.ChunkMesh> meshes() {
        return state.meshes;
    }

    public void clear() {
        if (worker != null) worker.shutdownNow();
        if (inFlight != null) inFlight.cancel(false);
        worker = null;
        inFlight = null;
        state = new State(0, -1, null);
        changed.clear();
        sweep = List.of();
        world = null;
        seed = OptionalLong.empty();
        lastRange = -1;
        sweepCursor = refreshCursor = refreshTicks = retryTicks = 0;
    }

    public void changed(ClientWorld level, int x, int z) {
        if (level != world || seed.isPresent() || lastRange < 0) return;
        if (Math.abs(x - centerChunkX) <= lastRange && Math.abs(z - centerChunkZ) <= lastRange) {
            changed.add(ChunkPos.toLong(x, z));
        }
    }

    public void tick(ClientWorld level, int cx, int cz, int bottom, int top,
                     int rangeChunks, boolean fluids, int topColor, int bottomColor,
                     boolean useSeed, String seedText) {
        if (retryTicks > 0) {
            retryTicks--;
            return;
        }
        OptionalLong nextSeed = useSeed ? parseSeed(level, seedText) : OptionalLong.empty();
        if (level == null || top < bottom || (useSeed && nextSeed.isEmpty())) {
            if (world != null) clear();
            return;
        }
        if (world != level || !seed.equals(nextSeed) || state.bottom != bottom || state.top != top) {
            clear();
            world = level;
            seed = nextSeed;
            var registries = level.getRegistryManager();
            int minY = level.getBottomY();
            int height = level.getHeight();
            state = new State(bottom, top, useSeed
                    ? () -> new SeedPreview(nextSeed.getAsLong(), registries, minY, height) : null);
        }
        if (inFlight != null) {
            if (!inFlight.isDone()) return;
            try {
                inFlight.join();
            } catch (CompletionException failure) {
                org.slf4j.LoggerFactory.getLogger("Cinder").error("Cave wall pass failed", failure.getCause());
                clear();
                retryTicks = 100;
                return;
            }
            inFlight = null;
        }

        int range = Math.clamp(rangeChunks, 2, MAX_RANGE);
        if (cx != centerChunkX || cz != centerChunkZ || range != lastRange) move(cx, cz, range);
        if (state.topColor != topColor || state.bottomColor != bottomColor || state.fluids != fluids) {
            state.topColor = topColor;
            state.bottomColor = bottomColor;
            state.fluids = fluids;
            state.dirty.addAll(state.grids.keySet());
        }

        boolean refresh = !useSeed && ++refreshTicks >= 10 && sweepCursor == sweep.size();
        if (sweepCursor == sweep.size() && changed.isEmpty() && state.dirty.isEmpty() && !refresh) return;
        List<ChunkVoxelGrid> batch = new ArrayList<>(BATCH_PER_TICK);
        List<Long> requests = useSeed ? new ArrayList<>(BATCH_PER_TICK) : List.of();

        // Reserve room for newly entered terrain even under constant block updates.
        int limit = sweepCursor == sweep.size() ? BATCH_PER_TICK : 2;
        while (!changed.isEmpty() && batch.size() < limit) {
            snapshot(changed.removeFirst(), batch);
        }
        int checked = 0;
        while (sweepCursor < sweep.size() && checked++ < REFRESH_SWEEP
                && batch.size() + requests.size() < BATCH_PER_TICK) {
            long key = sweep.get(sweepCursor++);
            if (state.grids.containsKey(key)) continue;
            if (useSeed) requests.add(key);
            else {
                boolean copied = false;
                for (int i = 0; i < batch.size(); i++) {
                    if (batch.get(i).key == key) {
                        copied = true;
                        break;
                    }
                }
                if (copied) continue;
                changed.remove(key);
                snapshot(key, batch);
            }
        }
        if (refresh && batch.isEmpty()) {
            refreshTicks = 0;
            for (int i = 0; i < Math.min(sweep.size(), REFRESH_SWEEP) && batch.isEmpty(); i++) {
                snapshot(sweep.get(refreshCursor), batch);
                refreshCursor = (refreshCursor + 1) % sweep.size();
            }
        }
        if (batch.isEmpty() && requests.isEmpty() && state.dirty.isEmpty()) return;
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "Cinder cave walls");
                thread.setDaemon(true);
                return thread;
            });
        }
        State current = state;
        inFlight = CompletableFuture.runAsync(() -> execute(current, batch, requests), worker);
    }

    private void snapshot(long key, List<ChunkVoxelGrid> batch) {
        WorldChunk chunk = world.getChunkManager().getChunk(ChunkPos.getPackedX(key),
                ChunkPos.getPackedZ(key), ChunkStatus.FULL, false);
        if (chunk == null) state.remove(key);
        else batch.add(ChunkVoxelGrid.fromChunk(chunk, key, 0, state.bottom, state.top));
    }

    private void move(int cx, int cz, int range) {
        centerChunkX = cx;
        centerChunkZ = cz;
        lastRange = range;
        sweepCursor = refreshCursor = refreshTicks = 0;
        changed.removeIf(key -> outside(key, cx, cz, range));
        var removed = new ArrayList<Long>();
        for (long key : state.grids.keySet()) if (outside(key, cx, cz, range)) removed.add(key);
        for (long key : removed) state.remove(key);
        int width = 2 * range + 1;
        sweep = new ArrayList<>(width * width);
        for (int ring = 0; ring <= range; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                sweep.add(ChunkPos.toLong(cx + dx, cz - ring));
                if (ring > 0) sweep.add(ChunkPos.toLong(cx + dx, cz + ring));
            }
            for (int dz = 1 - ring; dz < ring; dz++) {
                sweep.add(ChunkPos.toLong(cx - ring, cz + dz));
                sweep.add(ChunkPos.toLong(cx + ring, cz + dz));
            }
        }
    }

    private static boolean outside(long key, int centerX, int centerZ, int range) {
        return Math.abs(ChunkPos.getPackedX(key) - centerX) > range
                || Math.abs(ChunkPos.getPackedZ(key) - centerZ) > range;
    }

    private static void execute(State current, List<ChunkVoxelGrid> batch, List<Long> requests) {
        for (ChunkVoxelGrid snapshot : batch) {
            if (Thread.currentThread().isInterrupted()) return;
            current.put(snapshot.key, snapshot.build());
        }
        for (long key : requests) {
            if (Thread.currentThread().isInterrupted()) return;
            if (current.preview == null) current.preview = current.factory.get();
            byte[] grid = current.preview.grid(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key),
                    current.bottom, current.top);
            if (Thread.currentThread().isInterrupted()) return;
            current.put(key, grid);
        }

        int budget = MESHES_PER_PASS;
        var iterator = current.dirty.iterator();
        while (iterator.hasNext() && budget-- > 0 && !Thread.currentThread().isInterrupted()) {
            long key = iterator.next();
            iterator.remove();
            int x = ChunkPos.getPackedX(key);
            int z = ChunkPos.getPackedZ(key);
            WallMesher.ChunkMesh mesh = WallMesher.mesh(key, x * 16, z * 16, current.bottom, current.top,
                    current.grids.get(key), new byte[][]{
                        current.grids.get(ChunkPos.toLong(x + 1, z)),
                        current.grids.get(ChunkPos.toLong(x - 1, z)),
                        current.grids.get(ChunkPos.toLong(x, z + 1)),
                        current.grids.get(ChunkPos.toLong(x, z - 1)),
                    }, current.top, current.bottom, current.topColor, current.bottomColor, current.fluids);
            if (mesh == null) current.meshes.remove(key);
            else current.meshes.put(key, mesh);
        }
    }

    /**
     * Seed resolution, ported from the original: on an integrated server in the overworld
     * with a vanilla noise generator and a blank seed text, the level seed is used;
     * otherwise the text is parsed.
     */
    private static OptionalLong parseSeed(ClientWorld level, String seedText) {
        MinecraftClient client = MinecraftClient.getInstance();
        var server = client.getServer();
        OptionalLong seed = OptionalLong.empty();
        if (seedText == null || seedText.isBlank()) {
            if (level != null && level.getRegistryKey() == net.minecraft.world.World.OVERWORLD && server != null) {
                var generator = server.getOverworld().getChunkManager().getChunkGenerator();
                if (generator instanceof net.minecraft.world.gen.chunk.NoiseChunkGenerator noise
                        && noise.getSettings().matchesKey(
                        net.minecraft.world.gen.chunk.ChunkGeneratorSettings.OVERWORLD)) {
                    seed = OptionalLong.of(server.getOverworld().getSeed());
                }
            }
        } else {
            seed = net.minecraft.world.gen.GeneratorOptions.parseSeed(seedText.trim());
        }
        return seed;
    }
}
