package dev.cinder.visuals;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

final class LoadedChunkScan {
    private static final int MAX_PENDING = 4225;
    private final LongLinkedOpenHashSet pending = new LongLinkedOpenHashSet();
    private final LongOpenHashSet scanned = new LongOpenHashSet();
    private WorldChunk working;
    private int radius = -1;
    private int centerX, centerZ;
    private long lastRefresh;

    void clear() {
        pending.clear();
        scanned.clear();
        working = null;
        radius = -1;
        lastRefresh = 0;
    }

    void prioritize(int x, int z) {
        long key = ChunkPos.toLong(x, z);
        if (radius < 0 || outside(key)) return;
        scanned.remove(key);
        if (pending.size() < MAX_PENDING) pending.addAndMoveToFirst(key);
    }

    boolean outside(long key) {
        return Math.abs(ChunkPos.getPackedX(key) - centerX) > radius
                || Math.abs(ChunkPos.getPackedZ(key) - centerZ) > radius;
    }

    WorldChunk next(ClientWorld world, ChunkPos center, int distance) {
        return next(world, center, distance, true);
    }

    WorldChunk next(ClientWorld world, ChunkPos center, int distance, boolean repeat) {
        if (radius != distance || centerX != center.x || centerZ != center.z) {
            radius = distance;
            centerX = center.x;
            centerZ = center.z;
            scanned.removeIf(this::outside);
            pending.clear();
            seed(world);
        }
        if (working != null) {
            var pos = working.getPos();
            if (!outside(pos.toLong()) && loaded(world, pos.x, pos.z) == working) return working;
            working = null;
        }
        if (repeat && pending.isEmpty() && world.getTime() - lastRefresh >= 40) {
            scanned.clear();
            seed(world);
        }
        while (!pending.isEmpty()) {
            long key = pending.removeFirstLong();
            working = loaded(world, ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key));
            if (working != null) return working;
            scanned.remove(key);
        }
        return null;
    }

    void complete() {
        if (working == null) return;
        long key = working.getPos().toLong();
        scanned.add(key);
        pending.remove(key);
        working = null;
    }

    private void seed(ClientWorld world) {
        lastRefresh = world.getTime();
        offerLoaded(world, centerX, centerZ);
        for (int r = 1; r <= radius; r++) {
            for (int step = -r; step < r; step++) {
                offerLoaded(world, centerX + step, centerZ - r);
                offerLoaded(world, centerX + r, centerZ + step);
                offerLoaded(world, centerX - step, centerZ + r);
                offerLoaded(world, centerX - r, centerZ - step);
            }
        }
    }

    private void offerLoaded(ClientWorld world, int x, int z) {
        long key = ChunkPos.toLong(x, z);
        if (!scanned.contains(key) && loaded(world, x, z) != null) pending.add(key);
    }

    private static WorldChunk loaded(ClientWorld world, int x, int z) {
        return world.getChunkManager().getChunk(x, z, ChunkStatus.FULL, false);
    }
}
