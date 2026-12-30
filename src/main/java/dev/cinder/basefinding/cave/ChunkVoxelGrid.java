package dev.cinder.basefinding.cave;

import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.fluid.FluidState;

/**
 * Immutable voxel snapshot of one chunk column, ported from the original Cave Analyzer
 * chunk-grid class. Each cell is a 4-bit value (two cells per byte):
 *   ROCK=0, AIR=1, WATER=2, LAVA=3, SKY=4.
 * Cell order: {@code index(x,y,z,lo) = (y-lo) << 8 | z << 4 | x}, lowest layer first.
 * SKY marks air above the first non-log opaque block of a column, so surface air never
 * counts as cave volume. Paletted containers are copied on the client thread by
 * {@link #fromChunk} and only read on the worker thread afterwards.
 */
public final class ChunkVoxelGrid {
    public static final int ROCK = 0;
    public static final int AIR = 1;
    public static final int WATER = 2;
    public static final int LAVA = 3;
    public static final int SKY = 4;

    public final long key;
    public final int shape;
    public final int lo;
    public final int hi;
    private final int baseSection;
    private final net.minecraft.world.chunk.PalettedContainer<BlockState>[] sections;

    @SuppressWarnings("unchecked")
    private ChunkVoxelGrid(long key, int shape, int lo, int hi, int baseSection,
                           net.minecraft.world.chunk.PalettedContainer<BlockState>[] sections) {
        this.key = key;
        this.shape = shape;
        this.lo = lo;
        this.hi = hi;
        this.baseSection = baseSection;
        this.sections = sections;
    }

    /** Snapshot of a live, client-loaded chunk. Containers are copied for off-thread reads. */
    public static ChunkVoxelGrid fromChunk(WorldChunk chunk, long key, int shape, int lo, int hi) {
        return build(chunk, key, shape, lo, hi, true);
    }

    /** Snapshot for seed-preview chunks whose containers are already private copies. */
    public static ChunkVoxelGrid fromContainers(Chunk chunk, long key, int shape, int lo, int hi) {
        return build(chunk, key, shape, lo, hi, false);
    }

    private static ChunkVoxelGrid build(Chunk chunk, long key, int shape, int lo, int hi, boolean copy) {
        int base = lo >> 4;
        int topSection = chunk.sectionIndexToCoord(Math.max(0, chunk.getHighestNonEmptySection()));
        int count = Math.max(0, Math.max(topSection, hi >> 4) - base + 1);
        ChunkSection[] chunkSections = chunk.getSectionArray();
        @SuppressWarnings("unchecked")
        net.minecraft.world.chunk.PalettedContainer<BlockState>[] containers =
                new net.minecraft.world.chunk.PalettedContainer[count];
        for (int i = 0; i < count; i++) {
            int index = chunk.sectionCoordToIndex(base + i);
            if (index >= 0 && index < chunkSections.length) {
                ChunkSection section = chunkSections[index];
                if (section != null && !section.isEmpty()) {
                    var container = section.getBlockStateContainer();
                    containers[i] = copy ? container.copy() : container;
                }
            }
        }
        return new ChunkVoxelGrid(key, shape, lo, hi, base, containers);
    }

    public static int index(int x, int y, int z, int lo) {
        return y - lo << 8 | z << 4 | x;
    }

    /** Reads the 4-bit cell at flat nibble index {@code n}. */
    public static int nibble(byte[] grid, int n) {
        return grid[n >> 1] >> ((n & 1) << 2) & 15;
    }

    private static void setNibble(byte[] grid, int n, int value) {
        int shift = (n & 1) << 2;
        grid[n >> 1] = (byte) (grid[n >> 1] & ~(15 << shift) | value << shift);
    }

    /** Nibble write for the seed preview builder. */
    public static void setNibblePublic(byte[] grid, int n, int value) {
        setNibble(grid, n, value);
    }

    /** True for cells caves can occupy: air, water or lava. */
    public static boolean open(int value) {
        return value == AIR || value == WATER || value == LAVA;
    }

    /**
     * Builds the nibble grid, sweeping every column top-down so SKY can be marked
     * above the surface. Matches the original byte-for-byte, including the log
     * exemption that keeps tree trunks from starting the sky region early.
     */
    public byte[] build() {
        int layers = hi - lo + 1;
        byte[] grid = new byte[(layers << 8) + 1 >> 1];
        int top = ((baseSection + sections.length) << 4) - 1;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int sky = 0;
                for (int y = top; y >= lo; y--) {
                    int value;
                    var container = sections[(y >> 4) - baseSection];
                    if (container == null) {
                        // Empty section: sky above the surface line, air below it.
                        int surface = Math.max(lo, y & -16);
                        for (int fill = Math.min(hi, y); fill >= surface; fill--) {
                            setNibble(grid, index(x, fill, z, lo), sky == 0 ? SKY : AIR);
                        }
                        y = surface;
                        continue;
                    }
                    BlockState state = container.get(x, y & 15, z);
                    if (state.isOpaqueFullCube()) {
                        value = ROCK;
                        if (sky == 0 && !state.isIn(BlockTags.LOGS)) sky = 1;
                    } else if (sky == 0) {
                        value = SKY;
                    } else if (state.isAir()) {
                        value = AIR;
                    } else {
                        FluidState fluid = state.getFluidState();
                        if (fluid.isIn(FluidTags.LAVA)) value = LAVA;
                        else if (fluid.isIn(FluidTags.WATER)) value = WATER;
                        else value = AIR;
                    }
                    if (y <= hi) setNibble(grid, index(x, y, z, lo), value);
                }
            }
        }
        return grid;
    }

    /**
     * Merges a seed-preview fluid grid into this one: wherever a cell is open here and the
     * preview grid is non-rock, the preview value wins (ported from the original merge).
     */
    public static byte[] mergeFluids(byte[] grid, byte[] preview) {
        byte[] merged = grid.clone();
        int cells = Math.min(grid.length, preview.length) * 2;
        for (int n = 0; n < cells; n++) {
            if (open(nibble(grid, n)) && nibble(preview, n) != ROCK) setNibble(merged, n, FLUID_MARK);
        }
        return merged;
    }

    private static final int FLUID_MARK = 4; // nibble marker used by the original merge (water/lava pool)

    /** {airCells, openAirCells, openCells, openNonRockPreviewCells} statistics over two grids. */
    public static int[] stats(byte[] grid, byte[] preview) {
        int air = 0, openAir = 0, open = 0, openPreview = 0;
        int cells = Math.min(grid.length, preview.length) * 2;
        for (int n = 0; n < cells; n++) {
            int previewValue = nibble(preview, n);
            int value = nibble(grid, n);
            if (previewValue == AIR) {
                air++;
                if (open(value)) openAir++;
            }
            if (open(value)) {
                open++;
                if (previewValue != ROCK) openPreview++;
            }
        }
        return new int[]{air, openAir, open, openPreview};
    }
}
