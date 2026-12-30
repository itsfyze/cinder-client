package dev.cinder.basefinding.cave;

import java.util.Arrays;

/**
 * Builds wall quads from a chunk's voxel grid, reconstructed from the original mesher
 * contract (grid plus its four neighbours, vertical paint range, fluid option). A quad is
 * emitted on every rock/open boundary inside the configured vertical range; faces at chunk
 * borders are only emitted when the neighbour grid is present so shared boundaries are not
 * drawn twice. Colours blend from the bottom colour at the lowest wall to the top colour at
 * the highest; flooded boundaries tint blue/orange when fluids are enabled.
 */
public final class WallMesher {
    /** One chunk's rendered wall geometry. */
    public static final class ChunkMesh {
        public final long key;
        public final int originX;
        public final int originZ;
        public final int quadCount;
        final short[] positions; // chunk-local X/Z and world Y, 4 corners per quad
        final int[] colors;      // 1 argb per quad
        public final float minY;
        public final float maxY;

        ChunkMesh(long key, int originX, int originZ, int quadCount, short[] positions,
                  int[] colors, float minY, float maxY) {
            this.key = key;
            this.originX = originX;
            this.originZ = originZ;
            this.quadCount = quadCount;
            this.positions = positions;
            this.colors = colors;
            this.minY = minY;
            this.maxY = maxY;
        }
    }

    private static final int MAX_QUADS_PER_CHUNK = 4096;

    // Corners face into the open voxel. X and Z stay local until camera subtraction.
    private static final int[][] FACES = {
            {1,0,0, 1,0,1, 1,1,1, 1,1,0},
            {0,0,1, 0,0,0, 0,1,0, 0,1,1},
            {1,0,1, 0,0,1, 0,1,1, 1,1,1},
            {0,0,0, 1,0,0, 1,1,0, 0,1,0},
            {0,1,0, 1,1,0, 1,1,1, 0,1,1},
            {0,0,1, 1,0,1, 1,0,0, 0,0,0}
    };

    private static final class Scratch {
        final short[] positions = new short[MAX_QUADS_PER_CHUNK * 12];
        final int[] colors = new int[MAX_QUADS_PER_CHUNK];
    }

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);
    private static final int WATER_TINT = 0x2E6BFF;
    private static final int LAVA_TINT = 0xFF7A1F;

    /**
     * @param grid       chunk nibble grid ({@link ChunkVoxelGrid} format)
     * @param neighbours grids of the four horizontal neighbours (+x, -x, +z, -z), may be null
     * @param fromY      walls show from this height down
     * @param downToY    lowest height that gets walls
     * @param topColor   packed rgb at {@code fromY}
     * @param bottomColor packed rgb at {@code downToY}
     * @param fluids     tint water blue and lava orange
     */
    public static ChunkMesh mesh(long key, int originX, int originZ, int lo, int hi, byte[] grid,
                                 byte[][] neighbours, int fromY, int downToY,
                                 int topColor, int bottomColor, boolean fluids) {
        Scratch scratch = SCRATCH.get();
        int count = 0;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        float span = Math.max(1, fromY - downToY);
        int top = Math.min(hi, fromY);
        int bottom = Math.max(lo, downToY);

        scan:
        for (int y = bottom; y <= top; y++) {
            float t = Math.clamp((y - downToY) / span, 0.0F, 1.0F);
            int baseColor = blend(bottomColor & 0xFFFFFF, topColor & 0xFFFFFF, t);
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int value = ChunkVoxelGrid.nibble(grid, ChunkVoxelGrid.index(x, y, z, lo));
                    if (value == ChunkVoxelGrid.ROCK) continue;
                    int color = baseColor;
                    if (fluids && value == ChunkVoxelGrid.WATER) color = blend(color, WATER_TINT, 0.65F);
                    else if (fluids && value == ChunkVoxelGrid.LAVA) color = blend(color, LAVA_TINT, 0.65F);

                    // +x, -x, +z, -z, +y, -y faces; neighbour grids cover chunk borders.
                    for (int dir = 0; dir < 6; dir++) {
                        int dx = dir == 0 ? 1 : dir == 1 ? -1 : 0;
                        int dz = dir == 2 ? 1 : dir == 3 ? -1 : 0;
                        int dy = dir == 4 ? 1 : dir == 5 ? -1 : 0;
                        int nx = x + dx;
                        int ny = y + dy;
                        int nz = z + dz;
                        int neighbourValue;
                        if (ny < lo || ny > hi) {
                            neighbourValue = ChunkVoxelGrid.ROCK;
                        } else if (dx != 0 && (nx < 0 || nx > 15) || dz != 0 && (nz < 0 || nz > 15)) {
                            byte[] neighbour = neighbours == null ? null : neighbours[dir];
                            if (neighbour == null) continue;
                            int lx = dx != 0 ? (dx > 0 ? 0 : 15) : x;
                            int lz = dz != 0 ? (dz > 0 ? 0 : 15) : z;
                            neighbourValue = ChunkVoxelGrid.nibble(neighbour, ChunkVoxelGrid.index(lx, ny, lz, lo));
                        } else {
                            neighbourValue = ChunkVoxelGrid.nibble(grid, ChunkVoxelGrid.index(nx, ny, nz, lo));
                        }
                        if (neighbourValue != ChunkVoxelGrid.ROCK) continue;
                        int[] face = FACES[dir];
                        int start = count * 12;
                        for (int v = 0; v < 12; v += 3) {
                            scratch.positions[start + v] = (short) (x + face[v]);
                            scratch.positions[start + v + 1] = (short) (y + face[v + 1]);
                            scratch.positions[start + v + 2] = (short) (z + face[v + 2]);
                        }
                        minY = Math.min(minY, dir == 4 ? y + 1 : y);
                        maxY = Math.max(maxY, dir == 5 ? y : y + 1);
                        scratch.colors[count++] = 0xFF000000 | color;
                        if (count == MAX_QUADS_PER_CHUNK) break scan;
                    }
                }
            }
        }

        if (count == 0) return null;
        return new ChunkMesh(key, originX, originZ, count, Arrays.copyOf(scratch.positions, count * 12),
                Arrays.copyOf(scratch.colors, count), minY, maxY);
    }

    private static int blend(int a, int b, float t) {
        int ar = a >> 16 & 0xFF, ag = a >> 8 & 0xFF, ab = a & 0xFF;
        int br = b >> 16 & 0xFF, bg = b >> 8 & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return r << 16 | g << 8 | bl;
    }
}
