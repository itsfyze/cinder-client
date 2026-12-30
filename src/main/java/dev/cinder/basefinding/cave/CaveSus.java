package dev.cinder.basefinding.cave;

import dev.cinder.fabric.ui.CinderNotifications;
import dev.cinder.visuals.VisualContext;
import dev.cinder.visuals.VisualModule;
import dev.cinder.visuals.VisualRenderer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.text.Text;
import net.minecraft.block.BlockState;
import net.minecraft.state.property.Properties;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvents;
import net.minecraft.sound.SoundCategory;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.block.AmethystClusterBlock;
import net.minecraft.block.PointedDripstoneBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayerEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Cave Sus, natively ported from the supplied Yart addon module. Flags chunks that look
 * like players dug them: straight tunnels and shafts cut through natural stone, blocks
 * players leave behind, geodes whose buds grew into full clusters, long dripstone
 * stalactites grown under water, and sounds heard underground. Grouped suspicious chunks
 * draw animated area outlines, tunnel/shaft boxes, geode dots and fading sound pulses.
 *
 * <p>Detection scans run on the client thread under the original 3 ms-per-tick budget,
 * resumable through a chunk queue. All live world reads happen on the client thread;
 * rendering only touches cached, immutable report state.
 */
public final class CaveSus extends VisualModule {
    private static CaveSus instance;
    private static boolean eventsRegistered;

    public static final int TOP_Y = 7;
    private static final long SCAN_NANOS = 3_000_000L;
    private static final int MAX_RUN = 96;
    private static final int MAX_SEGMENTS = 48;
    private static final int MAX_HEARD = 80;
    private static final long ALERT_GAP_MS = 1500L;
    private static final int MIN_GROWTHS = 6;
    private static final int[][] PROFILES = {{1, 2}, {2, 2}, {1, 3}, {2, 3}};
    private static final int[][] WIDE_PROFILES = {PROFILES[0], PROFILES[1], PROFILES[2], PROFILES[3], {3, 3}};
    private static final int AMETHYST_COLOR = 0xB574FF;
    private static final int DRIP_COLOR = 0xE06860;
    private static final int AREA_AMBER = 0xFFB107;
    private static final int MAX_LABELS = 6;
    private static final int PLACED_CAP = 12;

    // Settings (original names, defaults and thresholds preserved).
    public int belowY = 7;
    public boolean tunnels = true;
    public boolean wideTunnels = false;
    public int minLength = 12;
    public boolean shafts = true;
    public int minShaft = 10;
    public boolean placedBlocks = true;
    public boolean amethyst = true;
    public int clusterRatio = 70;
    public boolean dripstone = true;
    public int dripLength = 6;
    public boolean sounds = true;
    public int soundTime = 30;
    public int threshold = 6;
    public int range = 16;
    public boolean showSegments = true;
    public int tunnelColor = 0x47E9FF;
    public int chunkColor = 0xFF63B4;
    public int soundColor = 0xFFA007;
    public int opacity = 80;
    public boolean labels = true;
    public boolean chat = true;
    public boolean ping = true;
    /** Action-style toggle: setting it to true forgets everything and scans again. */
    public boolean rescan = false;

    /** Optional diagnostics; off by default. Pushes a rate-limited summary to chat. */
    public boolean debug = false;

    private record Segment(VisualContext.Vec3[] corners, boolean dripstone, String kind) {
        Segment(double x0, double y0, double z0, double x1, double y1, double z1, boolean dripstone, String kind) {
            this(boxCorners(new VisualContext.Vec3(x0, y0, z0), new VisualContext.Vec3(x1, y1, z1)),
                    dripstone, kind);
        }
    }

    private record Report(int cx, int cz, int score, boolean flagged, String why,
                          List<Segment> segments, double[] geode, int clusters, int growths) {
    }

    private static final class Heard {
        final double x;
        final double y;
        final double z;
        final String what;
        final VisualContext.Vec3 min;
        final VisualContext.Vec3 max;
        final VisualContext.Vec3[] corners;
        long at;
        int times = 1;

        Heard(double x, double y, double z, String what, long at) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.what = what;
            this.min = new VisualContext.Vec3(x - 0.5, y - 0.5, z - 0.5);
            this.max = new VisualContext.Vec3(x + 0.5, y + 0.5, z + 0.5);
            this.corners = boxCorners(min, max);
            this.at = at;
        }
    }

    private record Area(List<Report> chunks, Report best, double distance) {
    }

    /** Pre-grouped area render state, rebuilt only when reports or the viewer move.
     *  The color stays live (rebuilt from chunkColor each frame) so setting changes
     *  recolor existing markers. */
    private record CachedArea(float strength, List<Report> chunks, Report best, double distance,
                              List<double[]> edges) {
    }

    // Built lazily: block constants must not be touched before the client is bootstrapped.
    private static Map<Block, Integer> PLACED;
    private static Map<Block, Integer> PLACED_WEAK;

    private final Map<Long, Report> reports = new HashMap<>();
    private final LinkedHashSet<Long> queue = new LinkedHashSet<>();
    private final List<Heard> heard = new ArrayList<>();
    private final Set<Long> alerted = new HashSet<>();
    private final BlockPos.Mutable probe = new BlockPos.Mutable();
    private final List<CachedArea> cachedAreas = new ArrayList<>();

    private record Rules(int limit, boolean tunnels, boolean wide, int length, boolean shafts,
                         int shaftLength, boolean placed, boolean amethyst, int ratio, boolean drip,
                         int dripLength, int threshold) {}

    private Rules rules() {
        return new Rules(limit(), tunnels, wideTunnels, minLength, shafts, minShaft,
                placedBlocks, amethyst, clusterRatio, dripstone, dripLength, threshold);
    }

    private Rules activeRules;
    private long pendingKey;
    private boolean pendingSound;
    private ClientWorld seenLevel;
    private boolean searchAll;
    private String pendingAlert;
    private int pendingMore;
    private long lastAlert;
    private long reportsVersion;
    private int cacheCx = Integer.MIN_VALUE;
    private int cacheCz = Integer.MIN_VALUE;
    private long cacheVersion = -1;
    private int cacheRange = -1;
    private int cacheThreshold = -1;
    private int debugTicks;
    private WorldChunk current;
    private int currentX;
    private int currentZ;

    // Private diagnostic counters (the QA probe reads them reflectively).
    private int debugScans;
    private int debugChunksScanned;
    private int debugAlerts;
    private int debugRenderSubmits;
    private int debugExceptions;
    private int debugScoreLast;
    private int debugMaxScore;
    private int debugFrames;
    private int debugDripBlocks;
    private int debugDripTips;
    private int debugDripRoot;
    private int debugDripWater;
    private int debugDripLen;
    private int debugDripEmitted;
    private String debugLastException = "";

    public void register() {
        instance = this;
        registerEvents();
    }

    public void release() {
        if (instance == this) instance = null;
        clear();
    }

    @Override
    public String id() {
        return "cave_sus";
    }

    @Override
    public void clear() {
        resetReports();
        searchAll = false;
        activeRules = null;
        seenLevel = null;
        heard.clear();
        lastAlert = 0;
        current = null;
        cacheCx = cacheCz = Integer.MIN_VALUE;
        cacheRange = cacheThreshold = -1;
        debugTicks = 0;
        debugScans = 0;
        debugChunksScanned = 0;
        debugAlerts = 0;
        debugRenderSubmits = 0;
        debugExceptions = 0;
        debugScoreLast = 0;
        debugMaxScore = 0;
        debugFrames = 0;
        debugDripBlocks = 0;
        debugDripTips = 0;
        debugDripRoot = 0;
        debugDripWater = 0;
        debugDripLen = 0;
        debugDripEmitted = 0;
        debugLastException = "";
    }

    private static void registerEvents() {
        if (eventsRegistered) return;
        eventsRegistered = true;
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            CaveSus self = instance;
            if (self != null && self.enabled() && level == self.seenLevel) {
                self.enqueue(chunk.getPos().toLong());
            }
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
            CaveSus self = instance;
            if (self != null && self.enabled() && level == self.seenLevel) {
                self.forget(chunk.getPos().toLong());
            }
        });
    }

    private void forget(long key) {
        queue.remove(key);
        if (reports.remove(key) != null) {
            reportsVersion++;
            cachedAreas.clear();
        }
        alerted.remove(key);
        if (pendingAlert != null && pendingKey == key) clearAlert();
    }

    private void clearAlert() {
        pendingAlert = null;
        pendingMore = 0;
        pendingKey = 0;
        pendingSound = false;
    }

    private void resetReports() {
        reports.clear();
        queue.clear();
        alerted.clear();
        cachedAreas.clear();
        cacheVersion = -1;
        reportsVersion++;
        clearAlert();
    }

    private void restart() {
        resetReports();
        activeRules = rules();
        searchAll = true;
    }

    private int limit() {
        return Math.min(TOP_Y, belowY);
    }

    /** Client-tick entry with the original 3 ms scan budget, resumable across ticks. */
    public void update(MinecraftClient client) {
        ClientWorld level = client.world;
        ClientPlayerEntity player = client.player;
        if (player == null || level == null) {
            if (seenLevel != null) clear();
            return;
        }
        if (level != seenLevel) {
            clear();
            seenLevel = level;
        }
        if (rescan || !rules().equals(activeRules)) {
            rescan = false;
            restart();
        }
        if (!sounds) {
            heard.clear();
            if (pendingSound) clearAlert();
        }
        if (searchAll) {
            searchAll = false;
            int radius = client.options.getClampedViewDistance() + 2;
            ChunkPos center = player.getChunkPos();
            List<long[]> order = new ArrayList<>();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    order.add(new long[]{dx * (long) dx + dz * (long) dz,
                            ChunkPos.toLong(center.x + dx, center.z + dz)});
                }
            }
            order.sort((a, b) -> Long.compare(a[0], b[0]));
            for (long[] o : order) enqueue(o[1]);
        }

        long deadline = System.nanoTime() + SCAN_NANOS;
        while (!queue.isEmpty() && System.nanoTime() < deadline) {
            long key = queue.removeFirst();
            WorldChunk chunk = level.getChunkManager().getChunk(ChunkPos.getPackedX(key),
                    ChunkPos.getPackedZ(key), net.minecraft.world.chunk.ChunkStatus.FULL, false);
            if (chunk != null) scanSafely(level, chunk);
            else forget(key);
        }

        long now = System.currentTimeMillis();
        long keep = soundTime * 1000L;
        heard.removeIf(h -> now - h.at > keep);
        if (pendingAlert != null && now - lastAlert >= ALERT_GAP_MS) {
            alert(pendingAlert, pendingMore);
            clearAlert();
            lastAlert = now;
        }
    }

    private void enqueue(long key) {
        queue.add(key);
    }

    public static void onBlockChanged(BlockPos pos, BlockState old, BlockState now) {
        CaveSus self = instance;
        if (self != null && self.enabled() && self.seenLevel != null
                && self.seenLevel == MinecraftClient.getInstance().world && pos.getY() < self.limit() + 4) {
            self.enqueue(ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4));
        }
    }

    private static void ensureWeights() {
        if (PLACED != null) return;
        PLACED = new HashMap<>();
        PLACED_WEAK = new HashMap<>();
        weigh(PLACED, 4, Blocks.CRAFTING_TABLE, Blocks.FURNACE, Blocks.BLAST_FURNACE, Blocks.SMOKER,
                Blocks.ENDER_CHEST, Blocks.SCAFFOLDING, Blocks.RED_BED, Blocks.WHITE_BED,
                Blocks.BLACK_BED, Blocks.SHULKER_BOX);
        weigh(PLACED, 2, Blocks.REDSTONE_TORCH, Blocks.REDSTONE_WALL_TORCH, Blocks.GLASS,
                Blocks.DIRT_PATH, Blocks.WATER_CAULDRON);
        weigh(PLACED_WEAK, 2, Blocks.TORCH, Blocks.WALL_TORCH, Blocks.SOUL_TORCH, Blocks.SOUL_WALL_TORCH,
                Blocks.LANTERN, Blocks.LADDER, Blocks.BARREL, Blocks.OBSIDIAN, Blocks.NETHERRACK);
        weigh(PLACED_WEAK, 1, Blocks.COBBLED_DEEPSLATE, Blocks.CHEST, Blocks.OAK_PLANKS,
                Blocks.POWERED_RAIL, Blocks.RAIL, Blocks.SPRUCE_PLANKS, Blocks.STONE_BRICKS,
                Blocks.SOUL_LANTERN, Blocks.SMOOTH_STONE);
    }

    private void scan(ClientWorld level, WorldChunk chunk) {
        ensureWeights();
        int limit = limit();
        int bottom = level.getBottomY();
        ChunkPos cp = chunk.getPos();
        int bx = cp.getStartX();
        int bz = cp.getStartZ();
        List<Segment> segments = new ArrayList<>();
        int tunnelBlocks = 0;
        int shaftBlocks = 0;
        int placedScore = 0;
        int clusters = 0;
        int growths = 0;
        int grownDrip = 0;
        double gx = 0.0;
        double gy = 0.0;
        double gz = 0.0;
        int budding = 0;
        int[][] profiles = wideTunnels ? WIDE_PROFILES : PROFILES;

        int needRun = minLength;
        int needShaft = minShaft;
        int needDrip = dripLength;
        current = chunk;
        currentX = cp.x;
        currentZ = cp.z;
        ChunkSection[] sections = chunk.getSectionArray();
        boolean structure = false;
        for (int i = 0; placedBlocks && i < sections.length && !structure; i++) {
            ChunkSection section = sections[i];
            int minY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(i));
            if (minY < limit && section != null && !section.isEmpty()) {
                structure = section.hasAny(CaveSus::structureBlock);
            }
        }

        int placedWeak = 0;
        for (int i = 0; i < sections.length; i++) {
            ChunkSection section = sections[i];
            int minY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(i));
            if (minY >= limit || section == null || section.isEmpty()) continue;
            boolean shapes = (tunnels || shafts) && section.hasAny(CaveSus::natural);
            if (!shapes && (!amethyst && !dripstone && !placedBlocks
                    || !section.hasAny(sx -> amethyst && sx.isOf(Blocks.BUDDING_AMETHYST)
                    || dripstone && sx.isOf(Blocks.POINTED_DRIPSTONE)
                    || placedBlocks && (PLACED.containsKey(sx.getBlock()) || PLACED_WEAK.containsKey(sx.getBlock()))))) {
                continue;
            }
            int top = Math.min(16, limit - minY);
            for (int y = 0; y < top; y++) {
                int wy = minY + y;
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState s = section.getBlockState(x, y, z);
                        int wx = bx + x;
                        int wz = bz + z;
                        if (placedBlocks) {
                            Integer w = PLACED.get(s.getBlock());
                            if (w != null) {
                                placedScore += w;
                            } else if (!structure && (w = PLACED_WEAK.get(s.getBlock())) != null) {
                                placedWeak += w;
                            }
                        }

                        if (amethyst && s.isOf(Blocks.BUDDING_AMETHYST)) {
                            budding++;
                            gx += wx;
                            gy += wy;
                            gz += wz;
                            for (Direction d : Direction.values()) {
                                BlockState n = level.getBlockState(
                                        probe.set(wx + d.getOffsetX(), wy + d.getOffsetY(), wz + d.getOffsetZ()));
                                if (n.getBlock() instanceof AmethystClusterBlock
                                        && n.get(Properties.FACING) == d) {
                                    growths++;
                                    if (n.isOf(Blocks.AMETHYST_CLUSTER)) clusters++;
                                }
                            }
                        }

                        if (dripstone && s.isOf(Blocks.POINTED_DRIPSTONE)
                                && s.get(PointedDripstoneBlock.VERTICAL_DIRECTION) == Direction.DOWN) {
                            debugDripBlocks++;
                            if (s.get(PointedDripstoneBlock.THICKNESS) == net.minecraft.block.enums.Thickness.TIP
                                    || s.get(PointedDripstoneBlock.THICKNESS) == net.minecraft.block.enums.Thickness.TIP_MERGE) {
                                debugDripTips++;
                            }
                            var t = s.get(PointedDripstoneBlock.THICKNESS);
                            if (t == net.minecraft.block.enums.Thickness.TIP
                                    || t == net.minecraft.block.enums.Thickness.TIP_MERGE) {
                                int len = 0;
                                int py;
                                for (py = wy; len < 32; py++) {
                                    BlockState up = level.getBlockState(probe.set(wx, py, wz));
                                    if (!up.isOf(Blocks.POINTED_DRIPSTONE)
                                            || up.get(PointedDripstoneBlock.VERTICAL_DIRECTION) != Direction.DOWN) {
                                        break;
                                    }
                                    len++;
                                }
                                boolean root = level.getBlockState(probe.set(wx, py, wz)).isOf(Blocks.DRIPSTONE_BLOCK);
                                boolean water = level.getFluidState(probe.set(wx, py + 1, wz))
                                        .isEqualAndStill(Fluids.WATER);
                                if (root) debugDripRoot++;
                                if (water) debugDripWater++;
                                debugDripLen = Math.max(debugDripLen, len);
                                if (root && water && len >= needDrip) {
                                    grownDrip++;
                                    if (segments.size() < MAX_SEGMENTS) {
                                        segments.add(new Segment(wx, wy, wz, wx + 1, py + 1, wz + 1,
                                                true, "Grown Dripstone"));
                                    }
                                }
                            }
                        }

                        if (shapes && open(s) && wy - 1 >= bottom) {
                            boolean floor = tunnels && naturalAt(level, wx, wy - 1, wz);
                            boolean roof = floor && (naturalAt(level, wx, wy + 2, wz)
                                    || naturalAt(level, wx, wy + 3, wz));
                            boolean walls = shafts && naturalAt(level, wx - 1, wy, wz)
                                    && naturalAt(level, wx, wy, wz - 1);
                            if (roof) {
                                for (int[] p : profiles) {
                                    if (tunnelX(level, wx, wy, wz, p[0], p[1])
                                            && (x == 0 || !tunnelX(level, wx - 1, wy, wz, p[0], p[1]))) {
                                        int back = 0;
                                        if (x == 0) {
                                            while (back < MAX_RUN && tunnelX(level, wx - 1 - back, wy, wz, p[0], p[1])) {
                                                back++;
                                            }
                                        }
                                        int forward = 1;
                                        while (forward < MAX_RUN && tunnelX(level, wx + forward, wy, wz, p[0], p[1])) {
                                            forward++;
                                        }
                                        if (back + forward >= needRun) {
                                            int end = Math.min(wx + forward, bx + 16);
                                            tunnelBlocks += end - wx;
                                            if (segments.size() < MAX_SEGMENTS) {
                                                segments.add(new Segment(wx, wy, wz, end, wy + p[1], wz + p[0],
                                                        false, p[0] + "x" + p[1] + " Tunnel"));
                                            }
                                        }
                                    }

                                    if (tunnelZ(level, wx, wy, wz, p[0], p[1])
                                            && (z == 0 || !tunnelZ(level, wx, wy, wz - 1, p[0], p[1]))) {
                                        int back = 0;
                                        if (z == 0) {
                                            while (back < MAX_RUN && tunnelZ(level, wx, wy, wz - 1 - back, p[0], p[1])) {
                                                back++;
                                            }
                                        }
                                        int forward = 1;
                                        while (forward < MAX_RUN && tunnelZ(level, wx, wy, wz + forward, p[0], p[1])) {
                                            forward++;
                                        }
                                        if (back + forward >= needRun) {
                                            int end = Math.min(wz + forward, bz + 16);
                                            tunnelBlocks += end - wz;
                                            if (segments.size() < MAX_SEGMENTS) {
                                                segments.add(new Segment(wx, wy, wz, wx + p[0], wy + p[1], end,
                                                        false, p[0] + "x" + p[1] + " Tunnel"));
                                            }
                                        }
                                    }
                                }
                            }

                            if (walls) {
                                for (int size = 1; size <= 2; size++) {
                                    if (shaft(level, wx, wy, wz, size) && !shaft(level, wx, wy - 1, wz, size)) {
                                        int len = 1;
                                        while (len < MAX_RUN && wy + len < limit
                                                && shaft(level, wx, wy + len, wz, size)) {
                                            len++;
                                        }
                                        if (len >= needShaft) {
                                            shaftBlocks += len;
                                            if (segments.size() < MAX_SEGMENTS) {
                                                segments.add(new Segment(wx, wy, wz, wx + size, wy + len, wz + size,
                                                        false, size + "x" + size + " Shaft"));
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        boolean fullGeode = growths >= MIN_GROWTHS && clusters * 100 >= clusterRatio * growths;
        int placed = Math.min(PLACED_CAP, placedScore + placedWeak);
        int score = tunnelBlocks / 3 + shaftBlocks / 3 + placed + (fullGeode ? 8 : 0) + grownDrip * 3;
        long key = cp.toLong();
        List<String> why = new ArrayList<>();
        if (tunnelBlocks > 0) why.add("tunnel " + tunnelBlocks + "m");
        if (shaftBlocks > 0) why.add("shaft " + shaftBlocks + "m");
        if (fullGeode) why.add("grown geode");
        if (grownDrip > 0) why.add("grown dripstone");
        if (placed > 0) why.add("player blocks");

        boolean caveSign = tunnelBlocks + shaftBlocks > 0 || fullGeode || grownDrip > 0;
        boolean flagged = score >= threshold && caveSign;
        double[] geode = fullGeode && budding > 0
                ? new double[]{gx / budding + 0.5, gy / budding + 0.5, gz / budding + 0.5} : null;
        if (!flagged) {
            alerted.remove(key);
            if (pendingKey == key && !pendingSound) clearAlert();
        }
        if (!flagged && segments.isEmpty() && geode == null) {
            if (reports.remove(key) != null) reportsVersion++;
        } else {
            Report was = reports.put(key, new Report(cp.x, cp.z, score, flagged,
                    String.join(" · ", why), List.copyOf(segments), geode, clusters, growths));
            reportsVersion++;
            if (flagged && (was == null || !was.flagged) && alerted.add(key)) {
                queueAlert(key, false, "Cave sus chunk at " + (bx + 8) + ", " + (bz + 8)
                        + " (score " + score + ": " + String.join(", ", why) + ")");
            }
        }

        debugScans++;
        debugChunksScanned++;
        debugDripEmitted += grownDrip;
        debugScoreLast = score;
        debugMaxScore = Math.max(debugMaxScore, score);
    }

    private static boolean open(BlockState s) {
        return s.getFluidState().isEmpty() && (s.isAir() || !s.blocksMovement());
    }

    private static boolean natural(BlockState s) {
        return s.isIn(BlockTags.BASE_STONE_OVERWORLD)
                || s.isIn(BlockTags.COAL_ORES)
                || s.isIn(BlockTags.IRON_ORES)
                || s.isIn(BlockTags.GOLD_ORES)
                || s.isIn(BlockTags.DIAMOND_ORES)
                || s.isIn(BlockTags.REDSTONE_ORES)
                || s.isIn(BlockTags.LAPIS_ORES)
                || s.isIn(BlockTags.EMERALD_ORES)
                || s.isIn(BlockTags.COPPER_ORES)
                || s.isOf(Blocks.GRAVEL)
                || s.isOf(Blocks.DIRT)
                || s.isOf(Blocks.CALCITE)
                || s.isOf(Blocks.SMOOTH_BASALT)
                || s.isOf(Blocks.CLAY)
                || s.isOf(Blocks.DRIPSTONE_BLOCK);
    }

    private static boolean structureBlock(BlockState s) {
        return s.isOf(Blocks.COBWEB)
                || s.isOf(Blocks.OAK_FENCE)
                || s.isOf(Blocks.MOSSY_COBBLESTONE)
                || s.isOf(Blocks.SPAWNER)
                || s.isOf(Blocks.SCULK)
                || s.isOf(Blocks.SCULK_SHRIEKER)
                || s.isOf(Blocks.MOSSY_STONE_BRICKS)
                || s.isOf(Blocks.END_PORTAL_FRAME)
                || s.isOf(Blocks.CRACKED_STONE_BRICKS)
                || s.isOf(Blocks.TUFF_BRICKS)
                || s.isOf(Blocks.TRIAL_SPAWNER)
                || s.isOf(Blocks.VAULT)
                || s.isOf(Blocks.REINFORCED_DEEPSLATE)
                || s.isOf(Blocks.CRYING_OBSIDIAN)
                || s.isOf(Blocks.SUSPICIOUS_GRAVEL)
                || s.isOf(Blocks.POLISHED_TUFF)
                || s.isOf(Blocks.DEEPSLATE_TILES)
                || s.isOf(Blocks.DEEPSLATE_BRICKS);
    }

    private BlockState stateAt(ClientWorld level, int x, int y, int z) {
        probe.set(x, y, z);
        return current != null && x >> 4 == currentX && z >> 4 == currentZ
                ? current.getBlockState(probe)
                : level.getBlockState(probe);
    }

    private boolean naturalAt(ClientWorld level, int x, int y, int z) {
        return natural(stateAt(level, x, y, z));
    }

    private boolean openAt(ClientWorld level, int x, int y, int z) {
        return open(stateAt(level, x, y, z));
    }

    private boolean tunnelX(ClientWorld level, int x, int y, int z, int w, int h) {
        for (int i = 0; i < w; i++) {
            if (!naturalAt(level, x, y - 1, z + i) || !naturalAt(level, x, y + h, z + i)) return false;
        }
        for (int j = 0; j < h; j++) {
            if (!naturalAt(level, x, y + j, z - 1) || !naturalAt(level, x, y + j, z + w)) return false;
            for (int i = 0; i < w; i++) {
                if (!openAt(level, x, y + j, z + i)) return false;
            }
        }
        return true;
    }

    private boolean tunnelZ(ClientWorld level, int x, int y, int z, int w, int h) {
        for (int i = 0; i < w; i++) {
            if (!naturalAt(level, x + i, y - 1, z) || !naturalAt(level, x + i, y + h, z)) return false;
        }
        for (int j = 0; j < h; j++) {
            if (!naturalAt(level, x - 1, y + j, z) || !naturalAt(level, x + w, y + j, z)) return false;
            for (int i = 0; i < w; i++) {
                if (!openAt(level, x + i, y + j, z)) return false;
            }
        }
        return true;
    }

    private boolean shaft(ClientWorld level, int x, int y, int z, int size) {
        for (int i = 0; i < size; i++) {
            for (int k = 0; k < size; k++) {
                if (!openAt(level, x + i, y, z + k)) return false;
            }
        }
        int i = 0;
        while (i < size) {
            if (naturalAt(level, x + i, y, z - 1) && naturalAt(level, x + i, y, z + size)) {
                if (naturalAt(level, x - 1, y, z + i) && naturalAt(level, x + size, y, z + i)) {
                    i++;
                    continue;
                }
                return false;
            }
            return false;
        }
        return true;
    }

    public static void onSound(PlaySoundS2CPacket packet) {
        CaveSus self = instance;
        if (self == null || !self.enabled() || !self.sounds || self.seenLevel == null) return;
        onSound(packet.getX(), packet.getY(), packet.getZ(),
                packet.getSound().value().id(), packet.getCategory());
    }

    public static void onSound(double x, double y, double z, Identifier id, SoundCategory source) {
        CaveSus self = instance;
        if (self == null || !self.enabled() || !self.sounds) return;
        String what = classify(id.getPath());
        if (what != null) self.hear(x, y, z, what);
    }

    public static void onLevelEvent(int type, BlockPos pos, int data) {
        CaveSus self = instance;
        if (self == null || !self.enabled() || !self.sounds || type != 2001) return;
        BlockState state = Block.getStateFromRawId(data);
        String name = state.getBlock().getName().getString();
        self.hear(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, "Broke " + name);
    }

    public static void onBreakProgress(BlockPos pos, int progress) {
        CaveSus self = instance;
        if (self == null || !self.enabled() || !self.sounds || progress < 0 || progress > 9) return;
        self.hear(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, "Mining");
    }

    static String classify(String path) {
        if (path.endsWith(".break")) return "Block broken";
        if (path.endsWith(".place")) return "Block placed";
        if (path.contains("shulker_box")) return "Shulker box";
        if (path.contains("ender_chest")) return "Ender chest";
        if (path.contains("chest.open") || path.contains("chest.close") || path.contains("chest.locked")) {
            return "Chest";
        }
        if (path.contains("barrel")) return "Barrel";
        if (path.contains("piston")) return "Piston";
        if (path.contains("anvil")) return "Anvil";
        if (path.contains("furnace") || path.contains("smoker")) return "Furnace";
        if (path.contains("crafter") || path.contains("dispenser") || path.contains("hopper")) return "Redstone";
        if (path.contains("door") || path.contains("fence_gate")) return "Door";
        if (path.startsWith("item.bucket")) return "Bucket";
        if (path.startsWith("item.flintandsteel") || path.startsWith("item.firecharge")) return "Fire";
        if (path.startsWith("entity.player.")) return "Player";
        if (!path.startsWith("entity.experience_orb") && !path.startsWith("entity.item.pickup")) {
            if (!path.startsWith("entity.generic.eat") && !path.startsWith("entity.generic.drink")) return null;
            return "Eating";
        }
        return "Item pickup";
    }

    private void hear(double x, double y, double z, String what) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (seenLevel == null || client.world != seenLevel || client.player == null || y >= limit() + 1
                || client.player.squaredDistanceTo(x, y, z) < 6.25) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Heard h : heard) {
            if (h.what.equals(what)
                    && (h.x - x) * (h.x - x) + (h.y - y) * (h.y - y) + (h.z - z) * (h.z - z) < 4.0) {
                h.at = now;
                h.times++;
                return;
            }
        }
        if (heard.size() >= MAX_HEARD) heard.remove(0);
        heard.add(new Heard(x, y, z, what, now));
        queueAlert(ChunkPos.toLong(MathHelper.floor(x) >> 4, MathHelper.floor(z) >> 4), true,
                "Heard " + what.toLowerCase(Locale.ROOT)
                + " at " + MathHelper.floor(x) + ", " + MathHelper.floor(y) + ", " + MathHelper.floor(z)
                + " (" + Math.round(Math.sqrt(client.player.squaredDistanceTo(x, y, z))) + "m)");
    }

    private void queueAlert(long key, boolean sound, String text) {
        if (pendingAlert != null) pendingMore++;
        pendingKey = key;
        pendingSound = sound;
        pendingAlert = text;
    }

    private void alert(String text, int more) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        String extra = more > 0 ? " (+" + more + " more)" : "";
        if (chat) {
            client.player.sendMessage(Text.literal("[Cinder] ").formatted(Formatting.LIGHT_PURPLE)
                    .append(Text.literal(text + extra).formatted(Formatting.GRAY)), false);
        }
        if (ping) {
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_BELL, 1.4F));
        }
        debugAlerts++;
        if (debug) {
            CinderNotifications.push("Cave Sus", text + extra, CinderNotifications.Type.INFO);
        }
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void tick(VisualContext context, VisualRenderer renderer) {
        update(MinecraftClient.getInstance());
        debugTick();
    }

    /** Rate-limited chat summary of the diagnostic counters (every 3 seconds). */
    private void debugTick() {
        if (!debug) return;
        if (++debugTicks < 60) return;
        debugTicks = 0;
        CinderNotifications.push("Cave Sus",
                "reports " + reports.size() + ", flagged " + flaggedCount()
                        + ", queued " + queue.size() + ", scans " + debugScans
                        + ", tunnels " + segmentCount("Tunnel") + ", shafts " + segmentCount("Shaft")
                        + ", geodes " + geodeCount() + ", heard " + heard.size()
                        + ", alerts " + debugAlerts + ", submits " + debugRenderSubmits
                        + ", max score " + debugMaxScore
                        + ", errors " + debugExceptions
                        + (debugLastException.isEmpty() ? "" : " last: " + debugLastException),
                CinderNotifications.Type.INFO);
    }

    @Override
    public void frame(VisualContext context, VisualRenderer renderer) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client.world;
        ClientPlayerEntity player = client.player;
        debugFrames++;
        if (!enabled() || player == null || world != seenLevel) {
            debugRenderSubmits = 0;
            return;
        }
        debugRenderSubmits = 0;
        float op = Math.clamp(opacity, 10, 100) / 100.0F;
        float t = (context.nowMs() % 3_600_000L) / 1000.0F;
        ChunkPos me = player.getChunkPos();
        int maxChunks = range;
        double eyeY = context.camera().y() + 0.02;
        int chunkRgb = chunkColor;

        for (Report r : reports.values()) {
            if (Math.max(Math.abs(r.cx() - me.x), Math.abs(r.cz() - me.z)) > maxChunks) continue;
            if (showSegments) {
                for (Segment s : r.segments()) {
                    drawSegment(renderer, s, op);
                }
            }
            if (r.geode() != null) {
                double[] g = r.geode();
                renderer.radialDisc(new VisualContext.Vec3(g[0], g[1], g[2]), 3.5, 20,
                        0xFF000000 | AMETHYST_COLOR, op, true);
                debugRenderSubmits++;
                if (labels) {
                    renderer.label(new VisualContext.Vec3(g[0], g[1] + 1.0, g[2]),
                            "Full Grown Geode · " + r.clusters() + "/" + r.growths() + " clusters · "
                                    + distance(g[0], g[2]) + "m",
                            1.0F, 0xFFFFFFFF, true);
                    debugRenderSubmits++;
                }
            }
        }

        drawAreas(context, renderer, op, t, eyeY, me, maxChunks, chunkRgb);
        if (sounds && !heard.isEmpty()) {
            long now = System.currentTimeMillis();
            float keep = soundTime * 1000.0F;
            int soundRgb = soundColor;
            int labelsDrawn = labels ? countAreaLabels() : MAX_LABELS;
            for (Heard h : heard) {
                float age = (now - h.at) / keep;
                float fade = op * (1.0F - age * 0.7F);
                renderer.boxSides(h.min, h.max, 0xFF000000 | soundRgb, fade * 0.35F, true);
                debugRenderSubmits++;
                drawEdges(renderer, h.corners, 0xFF000000 | soundRgb, fade);
                float pulse = (t * 0.8F + (float) (h.x * 0.13 + h.z * 0.07)) % 1.0F;
                if (pulse < 0.0F) pulse++;
                renderer.ring(new VisualContext.Vec3(h.x, h.y - 0.45, h.z),
                        (float) (0.6 + pulse * 2.4), 1.5F, 0xFF000000 | soundRgb,
                        fade * (1.0F - pulse));
                debugRenderSubmits++;
                if (labels && labelsDrawn < MAX_LABELS) {
                    long secs = (now - h.at) / 1000L;
                    String dim = Math.round(Math.sqrt(client.player.squaredDistanceTo(h.x, h.y, h.z)))
                            + "m · " + (secs == 0L ? "now" : secs + "s ago")
                            + (h.times > 1 ? " · x" + h.times : "");
                    renderer.label(new VisualContext.Vec3(h.x, h.y + 0.9, h.z), h.what + " · " + dim,
                            1.0F, 0xFFFFFFFF, true);
                    debugRenderSubmits++;
                    labelsDrawn++;
                }
            }
        }
    }

    private int countAreaLabels() {
        int drawn = 0;
        for (CachedArea area : cachedAreas) {
            if (area.distance() >= 0 && drawn < MAX_LABELS) drawn++;
        }
        return drawn;
    }

    private void drawSegment(VisualRenderer renderer, Segment s, float op) {
        int color = s.dripstone() ? DRIP_COLOR : tunnelColor;
        int argb = 0xFF000000 | (color & 0xFFFFFF);
        renderer.boxSides(s.corners()[0], s.corners()[7], argb, op * 0.22F, true);
        debugRenderSubmits++;
        drawEdges(renderer, s.corners(), argb, op);
    }

    private static VisualContext.Vec3[] boxCorners(VisualContext.Vec3 min, VisualContext.Vec3 max) {
        VisualContext.Vec3[] points = new VisualContext.Vec3[8];
        points[0] = min;
        points[7] = max;
        for (int i = 1; i < 7; i++) points[i] = edgeCorner(min, max, i);
        return points;
    }

    private void drawEdges(VisualRenderer renderer, VisualContext.Vec3[] corners, int argb, float alpha) {
        for (int[] edge : EDGE_INDICES) {
            renderer.lineDepth(corners[edge[0]], corners[edge[1]], 1.5F, argb, alpha, true);
        }
        debugRenderSubmits++;
    }

    private static final int[][] EDGE_INDICES = {
            {0, 1}, {2, 3}, {4, 5}, {6, 7}, // bottom
            {0, 2}, {1, 3}, {4, 6}, {5, 7}, // top
            {0, 4}, {1, 5}, {2, 6}, {3, 7}, // verticals
    };

    private static VisualContext.Vec3 edgeCorner(VisualContext.Vec3 min, VisualContext.Vec3 max, int c) {
        return new VisualContext.Vec3((c & 1) != 0 ? max.x() : min.x(),
                (c & 2) != 0 ? max.y() : min.y(),
                (c & 4) != 0 ? max.z() : min.z());
    }

    private static int lerpColor(int from, int to, float t) {
        int r = Math.round(MathHelper.lerp(t, (from >> 16) & 0xFF, (to >> 16) & 0xFF));
        int g = Math.round(MathHelper.lerp(t, (from >> 8) & 0xFF, (to >> 8) & 0xFF));
        int b = Math.round(MathHelper.lerp(t, from & 0xFF, to & 0xFF));
        return r << 16 | g << 8 | b;
    }

    private void drawAreas(VisualContext context, VisualRenderer renderer, float op, float t,
                           double y, ChunkPos me, int maxChunks, int chunkRgb) {
        rebuildAreaCache(me, maxChunks);
        if (cachedAreas.isEmpty()) return;
        int labelsDrawn = 0;
        for (CachedArea area : cachedAreas) {
            Report best = area.best();
            int rgb = lerpColor(AREA_AMBER, chunkRgb, area.strength());
            float breathe = 0.82F + 0.18F * (float) Math.sin(t * 2.2F + (best.cx() * 31 + best.cz()) * 0.7F);
            for (double[] e : area.edges()) {
                float alpha = op * breathe;
                renderer.lineDepth(new VisualContext.Vec3(e[0], y, e[1]),
                        new VisualContext.Vec3(e[2], y, e[3]), 5.0F, 0xFF000000 | rgb, alpha * 0.15F, true);
                renderer.lineDepth(new VisualContext.Vec3(e[0], y, e[1]),
                        new VisualContext.Vec3(e[2], y, e[3]), 1.6F, 0xFF000000 | rgb, alpha, true);
                debugRenderSubmits += 2;
            }
            double bx = best.cx() * 16 + 8;
            double bz = best.cz() * 16 + 8;
            for (int k = 0; k < 4; k++) {
                renderer.lineDepth(new VisualContext.Vec3(bx, y + k * 2.5, bz),
                        new VisualContext.Vec3(bx, y + (k + 1) * 2.5, bz), 2.5F, 0xFF000000 | rgb,
                        op * (0.8F - k * 0.18F), true);
                debugRenderSubmits++;
            }
            renderer.radialDisc(new VisualContext.Vec3(bx, y, bz), 2.5, 16, 0xFF000000 | rgb, op, true);
            debugRenderSubmits++;
            if (labels && labelsDrawn < MAX_LABELS) {
                String title = area.chunks().size() == 1
                        ? "Cave Sus " + best.score()
                        : "Cave Area · " + area.chunks().size() + " chunks";
                renderer.label(new VisualContext.Vec3(bx, y + 11.0, bz),
                        title + " · " + Math.round(area.distance()) + "m · " + best.why(),
                        1.0F, 0xFFFFFFFF, true);
                debugRenderSubmits++;
                labelsDrawn++;
            }
        }
    }

    /** Rebuilds the suspicious-area grouping only when reports or the viewer chunk change. */
    private void rebuildAreaCache(ChunkPos me, int maxChunks) {
        if (cacheCx == me.x && cacheCz == me.z && cacheVersion == reportsVersion
                && cacheRange == maxChunks && cacheThreshold == threshold) {
            return;
        }
        cacheCx = me.x;
        cacheCz = me.z;
        cacheVersion = reportsVersion;
        cacheRange = maxChunks;
        cacheThreshold = threshold;
        cachedAreas.clear();
        Map<Long, Report> marked = new LinkedHashMap<>();
        for (Report r : reports.values()) {
            if (r.flagged() && Math.max(Math.abs(r.cx() - me.x), Math.abs(r.cz() - me.z)) <= maxChunks) {
                marked.put(ChunkPos.toLong(r.cx(), r.cz()), r);
            }
        }
        if (marked.isEmpty()) return;
        List<Area> areas = new ArrayList<>();
        Set<Long> done = new HashSet<>();
        for (Map.Entry<Long, Report> start : marked.entrySet()) {
            if (!done.add(start.getKey())) continue;
            List<Report> group = new ArrayList<>();
            Deque<Report> todo = new ArrayDeque<>(List.of(start.getValue()));
            while (!todo.isEmpty()) {
                Report r = todo.poll();
                group.add(r);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        long k = ChunkPos.toLong(r.cx() + dx, r.cz() + dz);
                        Report n = marked.get(k);
                        if (n != null && done.add(k)) todo.add(n);
                    }
                }
            }
            Report best = group.get(0);
            for (Report r : group) {
                if (r.score() > best.score()) best = r;
            }
            areas.add(new Area(group, best, distance(best.cx() * 16 + 8, best.cz() * 16 + 8)));
        }
        areas.sort((a, b) -> Double.compare(a.distance(), b.distance()));
        for (Area area : areas) {
            float strength = Math.clamp((area.best().score() - threshold) / 30.0F, 0.0F, 1.0F);
            List<double[]> edges = new ArrayList<>();
            for (Report r : area.chunks()) {
                double x0 = r.cx() * 16.0;
                double z0 = r.cz() * 16.0;
                double x1 = x0 + 16.0;
                double z1 = z0 + 16.0;
                boolean n = !marked.containsKey(ChunkPos.toLong(r.cx(), r.cz() - 1));
                boolean s = !marked.containsKey(ChunkPos.toLong(r.cx(), r.cz() + 1));
                boolean w = !marked.containsKey(ChunkPos.toLong(r.cx() - 1, r.cz()));
                boolean e = !marked.containsKey(ChunkPos.toLong(r.cx() + 1, r.cz()));
                if (n) edges.add(new double[]{x0, z0, x1, z0});
                if (s) edges.add(new double[]{x0, z1, x1, z1});
                if (w) edges.add(new double[]{x0, z0, x0, z1});
                if (e) edges.add(new double[]{x1, z0, x1, z1});
            }
            cachedAreas.add(new CachedArea(strength, area.chunks(), area.best(), area.distance(), edges));
        }
    }

    private long distance(double x, double z) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return 0L;
        return Math.round(Math.sqrt(client.player.squaredDistanceTo(x, client.player.getY(), z)));
    }

    /** Forces a full immediate rescan of every loaded chunk (QA hook, mirrors the original's test entry). */
    public void rescanNow() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld level = client.world;
        if (!enabled() || level == null || client.player == null) return;
        if (level != seenLevel) {
            clear();
            seenLevel = level;
        }
        restart();
        searchAll = false;
        int radius = client.options.getClampedViewDistance() + 2;
        ChunkPos center = client.player.getChunkPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                enqueue(ChunkPos.toLong(center.x + dx, center.z + dz));
            }
        }
        while (!queue.isEmpty()) {
            long key = queue.removeFirst();
            WorldChunk chunk = level.getChunkManager().getChunk(ChunkPos.getPackedX(key),
                    ChunkPos.getPackedZ(key), net.minecraft.world.chunk.ChunkStatus.FULL, false);
            if (chunk != null) scanSafely(level, chunk);
        }
    }

    /** One chunk scan that cannot take the module down; failures land in the debug counters. */
    private void scanSafely(ClientWorld level, WorldChunk chunk) {
        try {
            scan(level, chunk);
        } catch (RuntimeException failure) {
            debugExceptions++;
            debugLastException = String.valueOf(failure);
            forget(chunk.getPos().toLong());
            if (debugExceptions == 1 || debugExceptions % 100 == 0) {
                org.slf4j.LoggerFactory.getLogger("Cinder").error("Cave Sus chunk scan failed", failure);
            }
        } finally {
            current = null;
        }
    }

    // ---------------------------------------------------------------- QA helpers

    public int alertedCount() {
        return alerted.size();
    }

    public int flaggedCount() {
        int n = 0;
        for (Report r : reports.values()) if (r.flagged()) n++;
        return n;
    }

    public int reportCount() {
        return reports.size();
    }

    public int queuedCount() {
        return queue.size();
    }

    public int segmentCount(String kind) {
        int n = 0;
        for (Report r : reports.values()) {
            for (Segment s : r.segments()) {
                if (s.kind().contains(kind)) n++;
            }
        }
        return n;
    }

    public int geodeCount() {
        int n = 0;
        for (Report r : reports.values()) if (r.geode() != null) n++;
        return n;
    }

    public int heardCount() {
        return heard.size();
    }

    /** Forces the pending alert through immediately (QA hook). */
    public void flushAlert() {
        if (pendingAlert == null) return;
        alert(pendingAlert, pendingMore);
        clearAlert();
        lastAlert = System.currentTimeMillis();
    }

    private static void weigh(Map<Block, Integer> map, int weight, Block... blocks) {
        for (Block b : blocks) map.put(b, weight);
    }
}
