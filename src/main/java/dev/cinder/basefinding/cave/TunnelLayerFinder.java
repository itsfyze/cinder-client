package dev.cinder.basefinding.cave;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Drill-tunnel detection, ported from the original tunnel finder class. The algorithm runs
 * on a sliding 4-layer window of a byte grid ({@code V}) whose encoding is:
 *   bit 0 (1) = rock, bit 1 (2) = air, bit 2 (4) = fluid/sky-open,
 *   bit 6 (64) = shallow rock (close to the surface), bit 7 (128) = varied (non-stone) rock.
 * Layer stride is {@code u = R * N}; the window layers are {@code layer..layer+3}.
 *
 * Pipeline per window: floor-candidate mask (3-high open space with rock below and above),
 * distance-field denoise, connected components, then a Hough transform with PCA refinement
 * that extracts straight 3x3 corridors and classifies their ends. All thresholds are the
 * original constants.
 */
public final class TunnelLayerFinder {
    /** How a tunnel segment terminates at one of its ends. */
    public enum End { OPEN, DEAD, EDGE }

    /** One detected tunnel segment in world coordinates. */
    public record Segment(int y, float x1, float z1, float x2, float z2, End start, End end) {}

    private static final byte ROCK = 1;
    private static final byte AIR = 2;
    private static final byte FLUID = 4;

    // Original constants.
    private static final int MIN_REGION_FLOOR_CELLS = 12; // fallback floor of region size
    private static final int GRID_LIMIT = 64;             // max grid width
    private static final int GRID_MAX = 128;              // hard max grid width
    private static final int ANGLES = 96;                 // Hough angle samples
    private static final float BIN = 0.5F;                // perpendicular bin size
    private static final float PCA_BAND = 1.6F;           // PCA inlier half-band
    private static final int PEAK_WINDOW = Math.round(6.4F); // Hough smoothing window
    private static final float RUN_STEP = 2.5F;           // max gap inside a run
    private static final float NEIGHBOUR_RADIUS = 5;      // denoise reach
    private static final int DENOISE_DISTANCE = 5;        // denoise distance threshold
    private static final float SAMPLE_STEP = 0.25F;       // wall ray step
    private static final float SAMPLE_REACH = 3.25F;      // max wall ray distance
    private static final int LINE_ATTEMPTS = 8;           // max lines per region

    /** Diagnostics for the QA probe. */
    public int debugRejectedSegments;
    public String debugLastReject = "";

    // Segment sample acceptance flags.
    private static final int F_FLOOR = 1;
    private static final int F_ENCLOSED = 2;
    private static final int F_VARIED = 4;
    private static final int F_WATER = 8;
    private static final int F_FLAT = 16;
    private static final int F_SKY = 32;
    private static final int F_WIDE = 64;
    private static final int[] PCA_ORDER = {1, 0, 2};

    private static final float[] COS = new float[ANGLES];
    private static final float[] SIN = new float[ANGLES];

    static {
        for (int i = 0; i < ANGLES; i++) {
            double angle = Math.PI * i / 96.0;
            COS[i] = (float) Math.cos(angle);
            SIN[i] = (float) Math.sin(angle);
        }
    }

    private byte[] V;
    private int R;
    private int N;
    private int u;
    private int minTunnelLength;
    private int minRegionCells;
    private List<Segment> out;

    // Reusable scratch buffers, sized on demand to avoid per-window allocations.
    private byte[] mask = new byte[0];
    private int[] distForward = new int[0];
    private int[] distBackward = new int[0];
    private int[] distCombined = new int[0];
    private int[] region = new int[0];
    private int[] labels = new int[0];
    private int[] histogram = new int[0];
    private int binOffset;
    private int labelRun;
    private float[] projections = new float[0];
    private float[] axisA = new float[0];
    private float[] axisB = new float[0];
    private boolean[] active = new boolean[0];
    private float[] runs = new float[0];
    private int[] samples = new int[0];
    private byte[] sampleStrip = new byte[0];

    /**
     * Scans the grid layers and appends found tunnel segments to {@code out}.
     *
     * @param grid            layer grid, encoding above
     * @param width           grid width (x cells)
     * @param depth           grid depth (z cells)
     * @param layers          number of layers in the grid
     * @param minTunnelLength shortest accepted tunnel, in blocks
     */
    public void find(byte[] grid, int width, int depth, int layers, int minTunnelLength, List<Segment> out) {
        this.V = grid;
        this.R = width;
        this.N = depth;
        this.u = width * depth;
        if (mask.length < u) {
            // Scratch buffers sized to one layer of the volume.
            mask = new byte[u];
            distForward = new int[u];
            distBackward = new int[u];
            distCombined = new int[u];
            region = new int[u];
            labels = new int[u];
            runs = new float[u];
        }
        this.minTunnelLength = minTunnelLength;
        this.minRegionCells = Math.max(MIN_REGION_FLOOR_CELLS, Math.round(minTunnelLength * 1.6F));
        this.out = out;
        int offset = (int) ((width + depth) / BIN) + 2;
        if (this.histogram.length < offset * 2 + 2) this.histogram = new int[offset * 2 + 2];
        this.binOffset = offset;

        for (int layer = 1; layer + 3 < layers; layer++) {
            if (Thread.currentThread().isInterrupted()) break;
            if (floorCandidates(layer) >= this.minRegionCells) {
                denoise();
                extractRegions(layer);
            }
        }
        this.V = null;
        this.out = null;
    }

    /** Open air or fluid inside the tunnel. */
    private boolean boundary(int i) {
        return (V[i] & 6) != 0;
    }

    /** Strictly rock. */
    private boolean rock(int i) {
        return (V[i] & 7) == ROCK;
    }

    /** Counts floor candidates for one window layer into {@code mask}; returns the count. */
    private int floorCandidates(int layer) {
        int count = 0;
        int base = layer * u;
        for (int cell = 0; cell < u; cell++) {
            int i = base + cell;
            boolean floor = boundary(i) && boundary(i + u) && boundary(i + 2 * u)
                    && rock(i - u) && rock(i + 3 * u);
            mask[cell] = (byte) (floor ? 1 : 0);
            if (floor) count++;
        }
        return count;
    }

    /**
     * Removes isolated noise with the original approximate distance transform: four
     * directional sweeps (each a forward pass into {@code distForward} and a backward pass
     * into {@code distBackward}) accumulate a minimum distance per cell into
     * {@code distCombined}; mask cells within 5 of the edge become core cells (value 2).
     */
    private void denoise() {
        Arrays.fill(distCombined, 0, u, Integer.MAX_VALUE);
        distance(1, 0);
        distance(0, 1);
        distance(1, 1);
        distance(1, -1);
        for (int cell = 0; cell < u; cell++) {
            if (mask[cell] != 0 && distCombined[cell] <= DENOISE_DISTANCE) mask[cell] = 2;
        }
    }

    private void distance(int dx, int dz) {
        boolean down = dz >= 0;
        for (int step = 0; step < N; step++) {
            int z = down ? step : N - 1 - step;
            for (int x = 0; x < R; x++) {
                int cell = z * R + x;
                if (mask[cell] == 0) {
                    distForward[cell] = 0;
                    continue;
                }
                int px = x - dx;
                int pz = z - dz;
                distForward[cell] = px >= 0 && px < R && pz >= 0 && pz < N
                        ? distForward[pz * R + px] + 1
                        : 1;
            }
        }
        for (int step = N - 1; step >= 0; step--) {
            int z = down ? step : N - 1 - step;
            for (int x = R - 1; x >= 0; x--) {
                int cell = z * R + x;
                if (mask[cell] == 0) continue;
                int px = x + dx;
                int pz = z + dz;
                distBackward[cell] = px >= 0 && px < R && pz >= 0 && pz < N && mask[pz * R + px] != 0
                        ? distBackward[pz * R + px]
                        : distForward[cell];
                distCombined[cell] = Math.min(distCombined[cell], distBackward[cell]);
            }
        }
    }

    /** Extracts connected mask regions and runs line extraction on each. */
    private void extractRegions(int layer) {
        for (int cell = 0; cell < u; cell++) {
            if (mask[cell] == 2 && labels[cell] != labelRun + 1) {
                int size = collectRegion(cell);
                if (size >= minRegionCells) extractLines(layer, size);
            }
        }
        labelRun++;
    }

    /** Flood-fills one region (5x5 neighbourhood) into {@code region}; returns its size. */
    private int collectRegion(int start) {
        int count = 0;
        region[count++] = start;
        labels[start] = labelRun + 1;
        int head = 0;
        while (head < count) {
            int cell = region[head];
            int x = cell % R;
            int z = cell / R;
            for (int nz = z - 2; nz <= z + 2; nz++) {
                if (nz < 0 || nz >= N) continue;
                for (int nx = x - 2; nx <= x + 2; nx++) {
                    if (nx < 0 || nx >= R) continue;
                    int n = nz * R + nx;
                    if (mask[n] == 2 && labels[n] != labelRun + 1) {
                        labels[n] = labelRun + 1;
                        region[count++] = n;
                    }
                }
            }
            head++;
        }
        return count;
    }

    /**
     * Hough-transform line extraction over one region, ported from the original: for up to
     * 8 iterations find the dominant axis, refine it with two weighted PCA passes, take the
     * longest contiguous projection run, emit it if long enough, then consume its cells.
     */
    private void extractLines(int layer, int size) {
        if (projections.length < size) {
            projections = new float[size];
            axisA = new float[size];
            active = new boolean[size];
            axisB = new float[size];
        }
        for (int i = 0; i < size; i++) {
            int cell = region[i];
            projections[i] = cell % R + 0.5F;
            axisB[i] = cell / R + 0.5F;
            active[i] = true;
        }
        int remaining = size;

        for (int attempt = 0; attempt < LINE_ATTEMPTS && remaining >= minRegionCells; attempt++) {
            int bestAngle = 0;
            float bestCount = 0;
            int bestBin = 0;
            for (int a = 0; a < ANGLES; a++) {
                float cos = SIN[a];
                float sin = COS[a];
                int peak = 0;
                int lowBin = Integer.MAX_VALUE;
                int highBin = Integer.MIN_VALUE;
                for (int i = 0; i < size; i++) {
                    if (!active[i]) continue;
                    int bin = (int) Math.floor((axisB[i] * COS[a] - projections[i] * SIN[a]) / BIN) + binOffset;
                    histogram[bin]++;
                    lowBin = Math.min(lowBin, bin);
                    highBin = Math.max(highBin, bin);
                }
                int window = 0;
                for (int bin = lowBin; bin <= highBin; bin++) {
                    window += histogram[bin];
                    if (bin - PEAK_WINDOW >= lowBin) window -= histogram[bin - PEAK_WINDOW];
                    if (window > bestCount) {
                        bestCount = window;
                        bestAngle = a;
                        bestBin = bin;
                    }
                }
                Arrays.fill(histogram, lowBin, highBin + 1, 0);
            }

            float cos = COS[bestAngle];
            float sin = SIN[bestAngle];
            float offset = (bestBin + 1 - PEAK_WINDOW / 2.0F - binOffset) * BIN;
            float px = -sin * offset;
            float pz = cos * offset;
            // Two PCA refinements of the axis through the inlier band.
            for (int pass = 0; pass < 2; pass++) {
                double count = 0;
                double sumX = 0;
                double sumZ = 0;
                for (int i = 0; i < size; i++) {
                    if (active[i] && Math.abs((projections[i] - px) * -sin + (axisB[i] - pz) * cos) <= PCA_BAND) {
                        count++;
                        sumX += projections[i];
                        sumZ += axisB[i];
                    }
                }
                if (count < 3.0) break;
                px = (float) (sumX / count);
                pz = (float) (sumZ / count);
                double cxx = 0;
                double cxz = 0;
                double czz = 0;
                for (int i = 0; i < size; i++) {
                    if (active[i] && Math.abs((projections[i] - px) * -sin + (axisB[i] - pz) * cos) <= PCA_BAND) {
                        double dx = projections[i] - px;
                        double dz = axisB[i] - pz;
                        cxx += dx * dx;
                        cxz += dx * dz;
                        czz += dz * dz;
                    }
                }
                double angle = 0.5 * Math.atan2(2.0 * cxz, cxx - czz);
                float ca = (float) Math.cos(angle);
                float sa = (float) Math.sin(angle);
                float rotated = ca * cos + sa * sin;
                if (Math.abs(rotated) >= 0.96F) {
                    cos = rotated < 0.0F ? -ca : ca;
                    sin = rotated < 0.0F ? -sa : sa;
                }
            }

            float alongX = -sin;
            float alongZ = cos;
            int runCount = 0;
            for (int i = 0; i < size; i++) {
                if (active[i] && Math.abs((projections[i] - px) * alongX + (axisB[i] - pz) * alongZ) <= PCA_BAND) {
                    runs[runCount++] = (projections[i] - px) * cos + (axisB[i] - pz) * sin;
                }
            }
            if (runCount == 0) return;
            Arrays.sort(runs, 0, runCount);
            int bestStart = 0;
            int bestEnd = 0;
            int start = 0;
            for (int i = 1; i <= runCount; i++) {
                if (i == runCount || runs[i] - runs[i - 1] > RUN_STEP) {
                    if (runs[i - 1] - runs[start] > runs[bestEnd] - runs[bestStart]) {
                        bestStart = start;
                        bestEnd = i - 1;
                    }
                    start = i;
                }
            }
            float runStart = runs[bestStart];
            float runEnd = runs[bestEnd];
            if (runEnd - runStart + 1.0F >= minTunnelLength) {
                emit(layer, runStart, runEnd, px, pz, cos, sin);
            }
            // Consume the cells of the emitted run and shrink the working set.
            int consumed = 0;
            for (int i = 0; i < size; i++) {
                if (active[i] && Math.abs((projections[i] - px) * alongX + (axisB[i] - pz) * alongZ) <= PCA_BAND) {
                    float t = (projections[i] - px) * cos + (axisB[i] - pz) * sin;
                    if (t >= runStart - 1.0F && t <= runEnd + 1.0F) {
                        active[i] = false;
                        consumed++;
                    }
                }
            }
            if (consumed == 0) break;
            remaining -= consumed;
        }
    }

    /**
     * Samples the strip along an accepted run every 0.5 blocks and splits it into
     * qualifying straight segments using the original acceptance ratios. Counters mirror
     * the original: floor-derived ratios, sky and water counted over the whole group
     * (including between-floor samples), varied rock capped relative to floor samples.
     */
    private void emit(int layer, float from, float to, float px, float pz, float cos, float sin) {
        float sideX = -sin;
        float sideZ = cos;
        int steps = (int) ((to - from) / BIN) + 1;
        if (sampleStrip.length < steps) sampleStrip = new byte[steps * 2];

        for (int i = 0; i < steps; i++) {
            float t = from + i * BIN;
            sampleStrip[i] = (byte) sample(layer, px + cos * t, pz + sin * t, sideX, sideZ);
        }

        int start = -1;
        int end = -1;
        int floors = 0;
        int enclosed = 0;
        int flat = 0;
        int wide = 0;
        int varied = 0;
        int sky = 0;
        int water = 0;
        int pendingWater = 0;
        int pendingSky = 0;
        for (int i = 0; i <= steps; i++) {
            byte s = i < steps ? sampleStrip[i] : 0;
            if ((s & F_FLOOR) != 0) {
                if (start < 0) start = i;
                end = i;
                floors++;
                if ((s & F_ENCLOSED) != 0) enclosed++;
                if ((s & F_FLAT) != 0) flat++;
                if ((s & F_WIDE) != 0) wide++;
                if ((s & F_VARIED) != 0) varied++;
                water += pendingWater;
                sky += pendingSky + ((s & F_SKY) != 0 ? 1 : 0);
                pendingWater = 0;
                pendingSky = 0;
            } else if (start >= 0) {
                pendingWater += (s & F_WATER) != 0 ? 1 : 0;
                pendingSky += (s & F_SKY) != 0 ? 1 : 0;
            }
            if (start >= 0 && (i >= steps || i - end > NEIGHBOUR_RADIUS)) {
                int length = end - start + 1;
                float blocks = (end - start) * BIN + 1.0F;
                boolean accept = blocks >= minTunnelLength
                        && floors * 5 >= length * 4
                        && enclosed * 10 >= floors * 7
                        && flat * 10 >= floors * 6
                        && wide * 10 >= floors * 9
                        && sky * 20 <= length
                        && water * 12 <= length
                        && varied * 4 <= floors;
                if (accept) {
                    emitSegment(layer, from + start * BIN - 0.5F, from + end * BIN + 0.5F, px, pz, cos, sin);
                } else {
                    debugRejectedSegments++;
                    debugLastReject = "len " + Math.round(blocks) + "m floors " + floors + "/" + length
                            + " enclosed " + enclosed + " flat " + flat + " wide " + wide;
                }
                start = -1;
                end = -1;
                floors = 0;
                enclosed = 0;
                flat = 0;
                wide = 0;
                varied = 0;
                sky = 0;
                water = 0;
                pendingWater = 0;
                pendingSky = 0;
            }
        }
    }

    private void emitSegment(int layer, float t0, float t1, float px, float pz, float cos, float sin) {
        float sideX = -sin;
        float sideZ = cos;
        End start = endState(layer, px + cos * (t0 - 1.0F), pz + sin * (t0 - 1.0F), sideX, sideZ);
        End end = endState(layer, px + cos * (t1 + 1.0F), pz + sin * (t1 + 1.0F), sideX, sideZ);
        out.add(new Segment(layer, px + cos * t0, pz + sin * t0, px + cos * t1, pz + sin * t1, start, end));
    }

    /**
     * Classifies one tunnel end by sampling three columns one block past it: fewer than two
     * open layers across the columns is a dead end, leaving the grid is an edge.
     */
    private End endState(int layer, float x, float z, float dx, float dz) {
        int open = 0;
        for (int offset = -1; offset <= 1; offset++) {
            int cell = cellAt(x + dx * offset, z + dz * offset);
            if (cell < 0) return End.EDGE;
            for (int h = 0; h < 3; h++) {
                int i = (layer + h) * u + cell;
                if ((V[i] & 1) == 0) return End.EDGE;
                open += boundary(i) ? 1 : 0;
            }
        }
        return open <= 2 ? End.DEAD : End.OPEN;
    }

    /**
     * Samples one position along the tunnel axis and returns the acceptance flags. Marches
     * sideways through rock up to 3.25 blocks at each of the three window layers, measuring
     * wall thickness and symmetry, exactly as the original classifier.
     */
    private int sample(int layer, float x, float z, float dx, float dz) {
        int flags = 0;
        int cell = cellAt(x, z);
        if (cell < 0) return 0;
        int base = layer * u + cell;
        int contacts = 0;
        int variedContacts = 0;
        for (int h = 0; h < 3; h++) {
            byte v = V[base + h * u];
            flags |= (v & 64) != 0 ? F_SKY : 0;
            flags |= (v & 128) != 0 ? F_WATER : 0;
        }
        if (boundary(base) && boundary(base + u) && boundary(base + 2 * u)) {
            boolean rockBelow = rock(base - u);
            boolean rockAbove = rock(base + 3 * u);
            contacts += (rockBelow ? 1 : 0) + (rockAbove ? 1 : 0);
            variedContacts += rockBelow && (V[base - u] & 128) != 0 ? 1 : 0;
            variedContacts += rockAbove && (V[base + 3 * u] & 128) != 0 ? 1 : 0;
            // Shallow is cumulative over the sample. The fluid flag belongs to one ray.
            this.sawShallow = false;
            float[] left = this.wallLeft;
            float[] right = this.wallRight;
            for (int h = 0; h < 3; h++) {
                float leftDepth = rockDepth(layer + h, x, z, -dx, -dz);
                boolean leftVaried = terminatedVaried;
                float rightDepth = rockDepth(layer + h, x, z, dx, dz);
                contacts += (leftDepth > 0.0F ? 1 : 0) + (rightDepth > 0.0F ? 1 : 0);
                variedContacts += (leftDepth > 0.0F && leftVaried ? 1 : 0)
                        + (rightDepth > 0.0F && terminatedVaried ? 1 : 0);
                left[h] = leftDepth;
                right[h] = rightDepth;
            }
            float thickness = -1.0F;
            float asymmetry = 0.0F;
            for (int h : PCA_ORDER) {
                if (left[h] > 0.0F && right[h] > 0.0F) {
                    thickness = left[h] + right[h];
                    asymmetry = Math.abs(right[h] - left[h]) / 2.0F;
                    break;
                }
            }
            if (contacts >= 6 && thickness >= 1.25F && thickness <= 4.75F && asymmetry <= 1.5F) flags |= F_FLOOR;
            if (rockBelow && rockAbove) flags |= F_ENCLOSED;
            if (uniform(left) && uniform(right)) flags |= F_FLAT;
            if (clearance(layer, cell, dx, dz) >= 3) flags |= F_WIDE;
            if (variedContacts * 2 > contacts) flags |= F_VARIED;
            if (sawShallow) flags |= F_SKY;
        }
        return flags;
    }

    private final float[] wallLeft = new float[3];
    private final float[] wallRight = new float[3];
    private boolean sawShallow;
    private boolean terminatedVaried;

    /**
     * Marches from inside the open space into the rock and returns the distance at which the
     * rock ends (-2 = blocked before any rock, -1 = no end within reach). Sets
     * {@code sawShallow} when the terminating rock cell is flagged shallow.
     */
    private float rockDepth(int layer, float x, float z, float dx, float dz) {
        for (float d = SAMPLE_STEP; d <= SAMPLE_REACH; d += SAMPLE_STEP) {
            int cell = cellAt(x + dx * d, z + dz * d);
            if (cell < 0) return -2.0F;
            int i = layer * u + cell;
            if ((V[i] & 1) == 0) return -2.0F;
            if ((V[i] & 64) != 0) sawShallow = true;
            if ((V[i] & 6) == 0) {
                terminatedVaried = (V[i] & 128) != 0;
                return d;
            }
        }
        return -1.0F;
    }

    /** Minimum open-cell run perpendicular to the axis across the three window layers. */
    private int clearance(int layer, int cell, float dx, float dz) {
        boolean alongX = Math.abs(dx) >= Math.abs(dz);
        int axisCell = alongX ? cell % R : cell / R;
        int axisLength = alongX ? R : N;
        int step = alongX ? 1 : R;
        int min = Integer.MAX_VALUE;
        for (int h = 0; h < 3; h++) {
            int i = (layer + h) * u + cell;
            int width = 1;
            for (int d = 1; d <= 4; d++) {
                if (axisCell - d < 0 || !boundary(i - d * step)) break;
                width++;
            }
            for (int d = 1; d <= 4; d++) {
                if (axisCell + d >= axisLength || !boundary(i + d * step)) break;
                width++;
            }
            min = Math.min(min, width);
        }
        return min;
    }

    private static boolean uniform(float[] depths) {
        float min = Math.min(depths[0], Math.min(depths[1], depths[2]));
        float max = Math.max(depths[0], Math.max(depths[1], depths[2]));
        return min > 0.0F && max - min <= 0.5F;
    }

    private int cellAt(float x, float z) {
        int cx = (int) Math.floor(x);
        int cz = (int) Math.floor(z);
        if (cx < 0 || cx >= R || cz < 0 || cz >= N) return -1;
        return cz * R + cx;
    }
}
