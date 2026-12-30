package dev.cinder.basefinding.cave;

import java.util.ArrayList;
import java.util.List;

/**
 * Cave detection core, reconstructed from the original CaveScan orchestration (the class
 * itself was not among the supplied files; its contract was recovered from the scan manager,
 * the module controller and the tunnel finder). Runs entirely on a worker thread over
 * immutable {@link ChunkVoxelGrid} snapshots captured on the client thread.
 *
 * <p>Volume: chunk-aligned, {@code layersBelow} blocks under the player down to the world
 * bottom and {@code layersAbove} above. Cells classify to rock/air/fluid; two extra flags
 * are derived per column:
 * <ul>
 *   <li>bit 6 (64): shallow cells within {@link #SHALLOW_DEPTH} of the column surface,</li>
 *   <li>bit 7 (128): flooded cells at or below the highest water cell of the column.</li>
 * </ul>
 * Caves are flood-filled floor-candidate components (same floor condition as tunnels,
 * 4-connected per layer); the 1-7 rating grows with the
 * floor area. Drill tunnels come from {@link TunnelLayerFinder} with the recovered
 * thresholds.
 */
public final class CaveScanner {
    /** Shallow-rock depth used for the sky/shaft flag. */
    private static final int SHALLOW_DEPTH = 8;

    /** One detected cave. */
    public static final class Cave {
        public final int rating;
        public final float x;
        public final float y;
        public final float z;
        public final float floor;
        public final int sizeX;
        public final int sizeY;
        public final int sizeZ;

        Cave(int rating, float x, float y, float z, float floor, int sizeX, int sizeY, int sizeZ) {
            this.rating = rating;
            this.x = x;
            this.y = y;
            this.z = z;
            this.floor = floor;
            this.sizeX = sizeX;
            this.sizeY = sizeY;
            this.sizeZ = sizeZ;
        }
    }

    /** Outcome of one scan pass. */
    public record Result(List<Cave> caves, List<TunnelLayerFinder.Segment> tunnels, long nanos) {}

    /** Diagnostics for the QA probe. */
    public int debugRejectedTunnels;
    public String debugLastReject = "";
    public int debugVolumeLayers;
    public int debugVolumeColumns;

    // Grid encoding for the detection volume. Open cells carry the rock bit as well
    // (air = 1|2, fluid = 1|4): the tunnel finder's ray marcher treats cells without
    // bit 0 (pure rock, sky, unfilled) as the wall it measures, and cells with bit 0
    // as the space it marches through. Pure rock is (value & 7) == ROCK.
    private static final int ROCK = 1;
    private static final int AIR = 3;
    private static final int FLUID = 5;
    private static final int SHALLOW = 64;
    private static final int FLOODED = 128;

    /**
     * Runs the full detection pass. {@code chunks} holds the world chunk snapshots whose
     * keys fall inside the volume; missing chunks leave rock (no detection there).
     */
    public Result run(List<ChunkVoxelGrid> chunks, int originChunkX, int originChunkZ,
                      int chunkRadius, int lo, int hi, int minTunnelLength, boolean findTunnels) {
        long start = System.nanoTime();
        int span = chunkRadius * 2 + 1;
        int volumeLo = Math.min(lo, hi);
        int volumeHi = Math.max(lo, hi);

        // Flatten every chunk into one big volume grid so cross-chunk structures connect.
        int gridWidth = span * 16;
        int layers = volumeHi - volumeLo + 1;
        debugVolumeLayers = layers;
        debugVolumeColumns = gridWidth * gridWidth;
        byte[] cells = new byte[layers * gridWidth * gridWidth];
        short[] surface = new short[gridWidth * gridWidth];
        short[] waterTop = new short[gridWidth * gridWidth];
        java.util.Arrays.fill(surface, (short) Short.MIN_VALUE);
        java.util.Arrays.fill(waterTop, (short) Short.MIN_VALUE);
        int strideZ = gridWidth;
        int strideY = gridWidth * gridWidth;

        for (ChunkVoxelGrid chunk : chunks) {
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            int cx = (int) net.minecraft.util.math.ChunkPos.getPackedX(chunk.key) - originChunkX + chunkRadius;
            int cz = (int) net.minecraft.util.math.ChunkPos.getPackedZ(chunk.key) - originChunkZ + chunkRadius;
            if (cx < 0 || cz < 0 || cx >= span || cz >= span) continue;
            byte[] grid = chunk.build();
            int chunkLo = chunk.lo;
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int gx = cx * 16 + x;
                    int gz = cz * 16 + z;
                    int columnVolume = gz * strideZ + gx;
                    short top = Short.MIN_VALUE;
                    short water = Short.MIN_VALUE;
                    for (int y = chunk.lo; y <= chunk.hi; y++) {
                        if (y < volumeLo || y > volumeHi) continue;
                        int value = ChunkVoxelGrid.nibble(grid, ChunkVoxelGrid.index(x, y, z, chunkLo));
                        int target = (y - volumeLo) * strideY + columnVolume;
                        switch (value) {
                            case ChunkVoxelGrid.ROCK -> cells[target] = ROCK;
                            case ChunkVoxelGrid.AIR -> cells[target] = AIR;
                            case ChunkVoxelGrid.WATER -> {
                                cells[target] = FLUID;
                                water = (short) Math.max(water, y);
                            }
                            case ChunkVoxelGrid.LAVA -> cells[target] = FLUID;
                            default -> cells[target] = 0; // SKY: open to the surface, not wall material
                        }
                        if (value != ChunkVoxelGrid.SKY && value != ChunkVoxelGrid.AIR
                                && value != ChunkVoxelGrid.WATER && value != ChunkVoxelGrid.LAVA) {
                            top = (short) Math.max(top, y);
                        }
                    }
                    surface[columnVolume] = top;
                    waterTop[columnVolume] = water;
                }
            }
        }

        // Derive the shallow and flooded flags per column.
        for (int gz = 0; gz < gridWidth; gz++) {
            for (int gx = 0; gx < gridWidth; gx++) {
                int column = gz * strideZ + gx;
                int top = surface[column];
                int water = waterTop[column];
                for (int y = volumeLo; y <= volumeHi; y++) {
                    byte value = cells[(y - volumeLo) * strideY + column];
                    if (value == 0) continue;
                    if (top != Short.MIN_VALUE && y >= top - SHALLOW_DEPTH) value |= SHALLOW;
                    if (water != Short.MIN_VALUE && y <= water) value |= FLOODED;
                    cells[(y - volumeLo) * strideY + column] = value;
                }
            }
        }

        return detect(cells, layers, volumeLo, originChunkX, originChunkZ, chunkRadius,
                findTunnels ? minTunnelLength : 0, start);
    }

    Result detect(byte[] cells, int layers, int volumeLo, int centerX, int centerZ, int chunkRadius,
                  int minTunnelLength, long start) {
        int gridWidth = (chunkRadius * 2 + 1) * 16;
        int x0 = (centerX - chunkRadius) * 16;
        int z0 = (centerZ - chunkRadius) * 16;
        List<Cave> caves = findCaves(cells, gridWidth, layers, volumeLo, x0, z0);
        List<TunnelLayerFinder.Segment> tunnels = new ArrayList<>();
        debugRejectedTunnels = 0;
        debugLastReject = "";
        if (minTunnelLength > 0) {
            // The original runs the finder over the whole volume at once: the strict
            // floor rule (rock below and above) spans five layers, so a 4-layer window
            // can never produce a candidate.
            TunnelLayerFinder finder = new TunnelLayerFinder();
            finder.find(cells, gridWidth, gridWidth, layers, minTunnelLength, tunnels);
            debugRejectedTunnels = finder.debugRejectedSegments;
            debugLastReject = finder.debugLastReject;
        }

        // Convert tunnel segments to world coordinates.
        List<TunnelLayerFinder.Segment> world = new ArrayList<>(tunnels.size());
        for (TunnelLayerFinder.Segment s : tunnels) {
            world.add(new TunnelLayerFinder.Segment(
                    volumeLo + s.y() + 1,
                    x0 + s.x1(),
                    z0 + s.z1(),
                    x0 + s.x2(),
                    z0 + s.z2(),
                    s.start(), s.end()));
        }
        return new Result(caves, world, System.nanoTime() - start);
    }

    // Three open cells above each floor rule out a second floor in the same column
    // within three layers. Every reachable component fits in one horizontal plane.
    private List<Cave> findCaves(byte[] cells, int width, int layers, int lo, int x0, int z0) {
        List<Cave> caves = new ArrayList<>();
        int plane = width * width;
        boolean[] mask = new boolean[plane];
        int[] queue = new int[plane];

        for (int layer = 1; layer + 3 < layers; layer++) {
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            int base = layer * plane;
            for (int cell = 0; cell < plane; cell++) {
                int i = base + cell;
                mask[cell] = (cells[i] & 6) != 0 && (cells[i + plane] & 6) != 0
                        && (cells[i + 2 * plane] & 6) != 0
                        && (cells[i - plane] & 7) == ROCK && (cells[i - plane] & SHALLOW) == 0;
            }
            for (int start = 0; start < plane; start++) {
                if (!mask[start]) continue;
                mask[start] = false;
                queue[0] = start;
                int count = 1;
                long sumX = 0, sumZ = 0;
                int minX = width, minZ = width, maxX = 0, maxZ = 0;
                for (int head = 0; head < count; head++) {
                    int cell = queue[head];
                    int x = cell % width;
                    int z = cell / width;
                    sumX += x;
                    sumZ += z;
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                    minZ = Math.min(minZ, z);
                    maxZ = Math.max(maxZ, z);
                    if (x > 0 && mask[cell - 1]) {
                        mask[cell - 1] = false;
                        queue[count++] = cell - 1;
                    }
                    if (x < width - 1 && mask[cell + 1]) {
                        mask[cell + 1] = false;
                        queue[count++] = cell + 1;
                    }
                    if (z > 0 && mask[cell - width]) {
                        mask[cell - width] = false;
                        queue[count++] = cell - width;
                    }
                    if (z < width - 1 && mask[cell + width]) {
                        mask[cell + width] = false;
                        queue[count++] = cell + width;
                    }
                }

                int rating = Math.clamp(Math.round(Math.log(count / 8.0) / Math.log(2)) + 1, 1, 7);
                caves.add(new Cave(rating, x0 + sumX / (float) count, lo + layer + 1.5F,
                        z0 + sumZ / (float) count, lo + layer + 1, maxX - minX + 1, 3, maxZ - minZ + 1));
            }
        }
        return caves;
    }
}
