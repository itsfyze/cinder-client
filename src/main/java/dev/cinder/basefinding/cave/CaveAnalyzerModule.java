package dev.cinder.basefinding.cave;

import dev.cinder.fabric.ui.CinderNotifications;
import dev.cinder.visuals.VisualContext;
import dev.cinder.visuals.VisualModule;
import dev.cinder.visuals.VisualRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayerEntity;

/**
 * Cave Analyzer, ported from the original module controller. Lights up cave walls through
 * rock, rates big caves 1-7 with beams and labels, and flags 3x3 drill tunnels dug by
 * players. Expensive detection runs on worker threads over immutable voxel snapshots taken
 * on the client thread; rendering only touches animation state.
 */
public final class CaveAnalyzerModule extends VisualModule {
    public enum WallSource { LOADED_CHUNKS, SEED }

    // Original constants.
    private static final int SNAPSHOTS_PER_TICK = 12;
    private static final int LAYERS_BELOW = 48;
    private static final int LAYERS_ABOVE = 40;
    private static final double RESCAN_MOVE_SQUARED = 6.0 * 6.0;
    private static final int RESCAN_WARMUP_TICKS = 15;
    private static final int RESCAN_INTERVAL_TICKS = 60;
    private static final int MAX_TUNNELS_TRACKED = 10;
    private static final int MAX_CHAT_TUNNELS = 3;
    private static final float BEAM_HEIGHT = 56.0F;

    // Walls group.
    public boolean walls = true;
    public WallSource wallSource = WallSource.LOADED_CHUNKS;
    public String worldSeed = "";
    public boolean wallBehindRock = true;
    public int wallsFromY = 40;
    public int wallsDownToY = -64;
    public int wallAlpha = 30;
    public int wallRangeChunks = 12;
    public int wallTopColor = 0x4FC8FF;
    public int wallBottomColor = 0xFF63B8;
    public boolean wallFluids = true;

    // Scan group.
    public int radius = 64;
    // Original default was 2 with the tooltip "Beams and labels only work while you're
    // below this height", which silenced the module at every normal cave height. Raised
    // so the analyzer works at all heights out of the box; lowering it restores the
    // original deep-only behaviour.
    public int belowY = 320;

    // Caves group.
    public int smallest = 2;
    public int closestFrom = 5;
    public int most = 8;

    // Drill tunnels group.
    public boolean tunnels = true;
    public int shortest = 12;
    public boolean tunnelChat = true;
    public boolean tunnelPath = true;

    // Beams group.
    public boolean beams = true;
    public int beamRange = 256;
    public int closestColor = 0xFF63B8;
    public int caveColor = 0xF3EEF8;
    public int tunnelColor = 0xFFB04A;

    // Labels group.
    public boolean labels = true;
    public int labelRange = 128;
    public float scale = 1.0F;
    public int opacity = 100;

    /** Optional diagnostics; off by default. Pushes a rate-limited summary to chat. */
    public boolean debug = false;

    private final ChunkWallScanner wallScanner = new ChunkWallScanner();
    private final CaveTracker caveTracker = new CaveTracker();
    private final TunnelTracker tunnelTracker = new TunnelTracker();
    private CaveScanner scanner = new CaveScanner();
    private Capture capture;
    private int scanRadius;
    private int scanShortest;

    private ClientWorld level;
    private ExecutorService worker;
    private Future<CaveScanner.Result> pendingScan;
    private boolean scannedOnce;
    private int ticksSinceScan;
    private double lastScanX;
    private double lastScanY;
    private double lastScanZ;
    private long lastFrameNanos;
    private long scanNanos;
    private int scans;
    private int tunnelCount;
    private boolean wallsActive;

    // Diagnostics (private so the reflection settings UI does not expose them; the QA
    // probe reads them reflectively).
    private int debugSnapshots;
    private int debugCaves;
    private int debugTunnels;
    private int debugMarkers;
    private int debugMeshQuads;
    private int debugFrameSubmits;
    private int debugWallSubmits;
    private int debugSubmits;
    private int debugExceptions;
    private int debugRejected;
    private int debugTicks;
    private String debugLastException = "";
    private String debugLastReject = "";

    @Override
    public String id() {
        return "cave_analyzer";
    }

    @Override
    public void clear() {
        if (pendingScan != null) {
            pendingScan.cancel(true);
            pendingScan = null;
        }
        if (worker != null) {
            worker.shutdownNow();
            worker = null;
        }
        wallScanner.clear();
        caveTracker.clear();
        tunnelTracker.clear();
        capture = null;
        scanner = new CaveScanner();
        scanNanos = 0;
        lastFrameNanos = 0;
        level = null;
        scannedOnce = false;
        ticksSinceScan = 0;
        scans = 0;
        tunnelCount = 0;
        wallsActive = false;
        debugSnapshots = 0;
        debugCaves = 0;
        debugTunnels = 0;
        debugMarkers = 0;
        debugMeshQuads = 0;
        debugFrameSubmits = 0;
        debugWallSubmits = 0;
        debugSubmits = 0;
        debugExceptions = 0;
        debugRejected = 0;
        debugTicks = 0;
        debugLastException = "";
        debugLastReject = "";
    }

    public void chunkChanged(ClientWorld world, int x, int z) {
        if (enabled() && walls && wallSource == WallSource.LOADED_CHUNKS) wallScanner.changed(world, x, z);
    }

    /** Client-tick entry, mirroring the original tick order. */
    public void update(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null) {
            if (level != null) clear();
            return;
        }
        if (world != level) {
            clear();
            level = world;
        }
        int nextRadius = Math.clamp((radius + 15) / 16, 1, 8);
        int nextShortest = tunnels ? shortest : 0;
        if (nextRadius != scanRadius || nextShortest != scanShortest) {
            capture = null;
            if (pendingScan != null) pendingScan.cancel(true);
            pendingScan = null;
            scanRadius = nextRadius;
            scanShortest = nextShortest;
            scannedOnce = false;
        }
        collectFinishedScan();

        if (!tunnels) tunnelTracker.clear();

        if (walls) {
            wallScanner.tick(world, player.getBlockX() >> 4, player.getBlockZ() >> 4,
                    wallsDownToY, wallsFromY, Math.clamp(wallRangeChunks, 2, ChunkWallScanner.MAX_RANGE),
                    wallFluids, wallTopColor, wallBottomColor, wallSource == WallSource.SEED, worldSeed);
        } else if (wallsActive) {
            wallScanner.clear();
        }
        wallsActive = walls;

        boolean underground = player.getY() < belowY;
        if (!underground) {
            if (capture != null) {
                capture = null;
                scannedOnce = false;
            }
            return;
        }
        ticksSinceScan++;
        if (capture != null) {
            continueScan(world);
            return;
        }
        if (pendingScan != null || ticksSinceScan < RESCAN_WARMUP_TICKS) return;
        double movedX = player.getX() - lastScanX;
        double movedY = player.getY() - lastScanY;
        double movedZ = player.getZ() - lastScanZ;
        if (scannedOnce && movedX * movedX + movedY * movedY + movedZ * movedZ < RESCAN_MOVE_SQUARED
                && ticksSinceScan < RESCAN_INTERVAL_TICKS) {
            return;
        }
        startScan(world, player);
    }

    /** Rate-limited chat summary of the diagnostic counters (every 3 seconds). */
    private void debugTick() {
        if (!debug) return;
        if (++debugTicks < 60) return;
        debugTicks = 0;
        int wallMeshes = wallScanner.meshes().size();
        CinderNotifications.push("Cave Analyzer",
                "scans " + scans + ", chunks " + debugSnapshots
                        + ", caves " + debugCaves + ", tunnels " + debugTunnels
                        + ", markers " + debugMarkers + ", wall meshes " + wallMeshes
                        + ", quads " + debugMeshQuads + ", submits " + debugSubmits
                        + ", rejected " + debugRejected
                        + (debugLastReject.isEmpty() ? "" : " (" + debugLastReject + ")")
                        + ", errors " + debugExceptions
                        + (debugLastException.isEmpty() ? "" : " last: " + debugLastException),
                CinderNotifications.Type.INFO);
    }

    /** Collects a finished cave scan and merges it into the trackers (client thread). */
    private void collectFinishedScan() {
        if (pendingScan == null || !pendingScan.isDone()) return;
        Future<CaveScanner.Result> future = pendingScan;
        pendingScan = null;
        try {
            CaveScanner.Result result = future.get();
            mergeScan(result);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
        } catch (java.util.concurrent.CancellationException ignored) {
        } catch (java.util.concurrent.ExecutionException failure) {
            debugExceptions++;
            debugLastException = String.valueOf(failure.getCause());
            org.slf4j.LoggerFactory.getLogger("Cinder")
                    .error("Cave Analyzer scan failed", failure.getCause());
        }
    }

    private void mergeScan(CaveScanner.Result result) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) return;
        double reach = Math.max(beamRange, labelRange) + 64.0;
        caveTracker.update(result, player.getX(), player.getY(), player.getZ(), reach, closestFrom);
        if (tunnels) {
            tunnelTracker.update(result.tunnels(), player.getX(), player.getZ(), reach);
            tunnelTracker.expire(player.getX(), player.getZ(), reach, MAX_TUNNELS_TRACKED);
            announceTunnels();
        }
        scanNanos = result.nanos();
        scans++;
        debugCaves = result.caves().size();
        debugTunnels = result.tunnels().size();
        debugRejected = scanner.debugRejectedTunnels;
        if (scanner.debugLastReject.isEmpty()) {
            int hidden = 0;
            for (CaveScanner.Cave cave : result.caves()) if (cave.rating < smallest) hidden++;
            debugLastReject = hidden > 0 ? hidden + " caves below smallest" : "";
        } else {
            debugLastReject = scanner.debugLastReject;
        }
    }

    private static final class Capture {
        final ChunkPos center;
        final int radius;
        final int width;
        final int lo;
        final int hi;
        final List<ChunkVoxelGrid> snapshots;
        int cursor;

        Capture(ChunkPos center, int radius, int lo, int hi) {
            this.center = center;
            this.radius = radius;
            this.width = 2 * radius + 1;
            this.lo = lo;
            this.hi = hi;
            snapshots = new ArrayList<>(width * width);
        }
    }

    private void startScan(ClientWorld world, ClientPlayerEntity player) {
        int lo = Math.max(world.getBottomY(), player.getBlockY() - LAYERS_BELOW);
        int hi = Math.min(world.getTopYInclusive(), player.getBlockY() + LAYERS_ABOVE);
        if (hi < lo) return;
        scannedOnce = true;
        ticksSinceScan = 0;
        lastScanX = player.getX();
        lastScanY = player.getY();
        lastScanZ = player.getZ();
        capture = new Capture(player.getChunkPos(), scanRadius, lo, hi);
        continueScan(world);
    }

    private void continueScan(ClientWorld world) {
        Capture pass = capture;
        int total = pass.width * pass.width;
        int end = Math.min(total, pass.cursor + SNAPSHOTS_PER_TICK);
        while (pass.cursor < end) {
            int cx = pass.center.x + pass.cursor / pass.width - pass.radius;
            int cz = pass.center.z + pass.cursor % pass.width - pass.radius;
            pass.cursor++;
            WorldChunk chunk = world.getChunkManager().getChunk(cx, cz, ChunkStatus.FULL, false);
            if (chunk != null) pass.snapshots.add(ChunkVoxelGrid.fromChunk(chunk,
                    ChunkPos.toLong(cx, cz), 0, pass.lo, pass.hi));
        }
        if (pass.cursor < total) return;
        capture = null;
        debugSnapshots = pass.snapshots.size();
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "Cinder cave scan");
                thread.setDaemon(true);
                return thread;
            });
        }
        int shortestLength = scanShortest;
        CaveScanner job = new CaveScanner();
        scanner = job;
        pendingScan = worker.submit(() -> job.run(pass.snapshots, pass.center.x, pass.center.z,
                pass.radius, pass.lo, pass.hi, shortestLength, shortestLength > 0));
    }

    /** Chat notifications for newly detected drill tunnels, capped like the original. */
    private void announceTunnels() {
        List<TunnelTracker.Tracked> found = tunnelTracker.takeDiscovered();
        if (found.isEmpty() || !tunnelChat) return;
        int shown = 0;
        for (TunnelTracker.Tracked entry : found) {
            if (shown == MAX_CHAT_TUNNELS) {
                int remaining = found.size() - shown;
                String message = remaining == 1 ? " more drill tunnel" : " more drill tunnels";
                CinderNotifications.push("Cave Analyzer", "And " + remaining + message + " around you.",
                        CinderNotifications.Type.INFO);
                break;
            }
            TunnelLayerFinder.Segment segment = entry.segment;
            int length = Math.round(entry.length());
            String heading = heading(segment.x2() - segment.x1(), segment.z2() - segment.z1());
            CinderNotifications.push("Cave Analyzer",
                    "Drill tunnel " + length + " long, heading " + heading
                            + ", at " + Math.round(segment.x1()) + ", " + segment.y()
                            + ", " + Math.round(segment.z1()),
                    CinderNotifications.Type.INFO);
            shown++;
        }
        tunnelCount += found.size();
    }

    private static final String[] HEADINGS = {"north", "north-east", "east", "south-east",
            "south", "south-west", "west", "north-west"};

    static String heading(float dx, float dz) {
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        return HEADINGS[(int) Math.round(angle / 45.0) & 7];
    }

    @Override
    public void tick(VisualContext context, VisualRenderer renderer) {
        update(MinecraftClient.getInstance());
        debugTick();
    }

    @Override
    public void frame(VisualContext context, VisualRenderer renderer) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client.world;
        ClientPlayerEntity player = client.player;
        if (!enabled() || world == null || world != level || player == null) return;
        long now = System.nanoTime();
        float delta = lastFrameNanos == 0 ? 0.1F : Math.clamp((now - lastFrameNanos) / 1.0E9F, 0f, 0.1f);
        lastFrameNanos = now;
        boolean underground = player.getY() < belowY;

        renderWalls(client, context, renderer);
        caveTracker.animate(delta, underground);
        tunnelTracker.animate(delta, underground && tunnels);
        renderMarkers(context, renderer, player, underground);
    }

    private void renderWalls(MinecraftClient client, VisualContext context, VisualRenderer renderer) {
        debugFrameSubmits = 0;
        debugWallSubmits = 0;
        var meshes = wallScanner.meshes();
        if (!enabled() || !walls) {
            debugMeshQuads = 0;
            return;
        }
        if (meshes.isEmpty()) {
            debugMeshQuads = 0;
            return;
        }
        float alpha = client.options.hudHidden ? 0.0F : Math.clamp(wallAlpha, 0, 100) / 100.0F;
        if (alpha <= 0.0F) {
            debugMeshQuads = 0;
            return;
        }
        double cameraX = context.camera().x();
        double cameraY = context.camera().y();
        double cameraZ = context.camera().z();
        double reach = Math.clamp(wallRangeChunks, 2, ChunkWallScanner.MAX_RANGE) * 16.0;
        Vec3d camera = new Vec3d(cameraX, cameraY, cameraZ);
        int submits = 0;
        int quads = 0;
        for (WallMesher.ChunkMesh mesh : meshes.values()) {
            quads += mesh.quadCount;
            double mx = mesh.originX + 8.0;
            double mz = mesh.originZ + 8.0;
            double distance = Math.sqrt(square(mx - cameraX) + square(mz - cameraZ));
            if (distance - 16.0 > reach) continue;
            float fade = opacityAt(distance - 8.0, (float) reach);
            if (fade <= 0.01F) continue;
            if (!renderer.inView(new VisualContext.Vec3(mesh.originX, mesh.minY, mesh.originZ),
                    new VisualContext.Vec3(mesh.originX + 16, mesh.maxY, mesh.originZ + 16))) continue;
            if (wallBehindRock && hasLineOfSight(client, camera, mx, mesh.maxY, mz)) continue;
            submits += renderer.blockQuads(mesh.originX, mesh.originZ, mesh.positions, mesh.colors, alpha * fade, true);
        }
        debugSubmits = (int) Math.min(Integer.MAX_VALUE, (long) debugSubmits + submits);
        debugFrameSubmits = debugWallSubmits = submits;
        debugMeshQuads = quads;
    }

    private void renderMarkers(VisualContext context, VisualRenderer renderer,
                               ClientPlayerEntity player, boolean underground) {
        int alphaScale = Math.clamp(opacity, 10, 100);
        debugMarkers = caveTracker.tracked().size() + tunnelTracker.tracked().size();
        int submits = 0;
        // Cave beams and labels.
        if (beams || labels) {
            List<CaveTracker.Tracked> visible = caveTracker.visible(
                    player.getX(), player.getY(), player.getZ(), smallest, closestFrom, most);
            for (CaveTracker.Tracked entry : visible) {
                CaveScanner.Cave cave = entry.cave;
                double dx = cave.x - player.getX();
                double dy = cave.y - player.getY();
                double dz = cave.z - player.getZ();
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                float fade = entry.fade * opacityAt(distance, beamRange);
                int color = caveTracker.isClosest(entry) ? closestColor : caveColor;
                if (beams && fade > 0.01F && distance <= beamRange) {
                    double pulse = 0.75 + 0.25 * Math.sin(context.nowMs() / 1000.0 * Math.PI * 2.0 / 2.4);
                    renderer.spawnerBeam(cave.x, cave.z, cave.floor, cave.floor + BEAM_HEIGHT * entry.fade,
                            1.2, 0xFF000000 | (color & 0xFFFFFF),
                            (float) (fade * alphaScale / 100.0), pulse, true);
                    submits++;
                }
                if (labels && underground) {
                    float labelFade = entry.fade * opacityAt(distance, labelRange);
                    if (labelFade > 0.01F && distance <= labelRange) {
                        String title = caveTracker.isClosest(entry) ? "Closest " : "Cave ";
                        String text = title + cave.rating + "/7 · " + Math.round(distance) + "m";
                        renderer.label(new VisualContext.Vec3(cave.x, cave.y + 2.5, cave.z), text,
                                scale * labelFade, 0xFFFFFFFF, true);
                        submits++;
                    }
                }
            }
        }
        // Tunnel beams, path lines and labels.
        if (tunnels) {
            for (TunnelTracker.Tracked entry : tunnelTracker.tracked()) {
                TunnelLayerFinder.Segment segment = entry.segment;
                double mx = entry.centerX();
                double mz = entry.centerZ();
                double dx = mx - player.getX();
                double dz = mz - player.getZ();
                double distance = Math.sqrt(dx * dx + dz * dz);
                float fade = entry.fade * opacityAt(distance, beamRange);
                int argb = 0xFF000000 | (tunnelColor & 0xFFFFFF);
                if (beams && fade > 0.01F && distance <= beamRange) {
                    double pulse = 0.75 + 0.25 * Math.sin(context.nowMs() / 1000.0 * Math.PI * 2.0 / 2.4);
                    renderer.spawnerBeam(mx, mz, segment.y() - 1.0, segment.y() + BEAM_HEIGHT * entry.fade,
                            0.8, argb, (float) (fade * alphaScale / 100.0), pulse, true);
                    submits++;
                }
                if (tunnelPath && fade > 0.01F) {
                    VisualContext.Vec3 a = new VisualContext.Vec3(segment.x1(), segment.y() + 1.05, segment.z1());
                    VisualContext.Vec3 b = new VisualContext.Vec3(segment.x2(), segment.y() + 1.05, segment.z2());
                    renderer.lineDepth(a, b, 1.5F, argb, fade * 0.9F, true);
                    submits++;
                }
                if (labels && underground) {
                    float labelFade = entry.fade * opacityAt(distance, labelRange);
                    if (labelFade > 0.01F && distance <= labelRange) {
                        String text = "Drill tunnel · " + Math.round(entry.length()) + "m · "
                                + Math.round(distance) + "m";
                        renderer.label(new VisualContext.Vec3(mx, segment.y() + 3.0, mz), text,
                                scale * labelFade, 0xFFFFFFFF, true);
                        submits++;
                    }
                }
            }
        }
        debugSubmits = (int) Math.min(Integer.MAX_VALUE, (long) debugSubmits + submits);
        debugFrameSubmits += submits;
    }

    /**
     * Distance opacity, ported from the original fade helper: smoothstep ramp-in between 5
     * and 12 blocks and ramp-out over the last 20% of the range.
     */
    private static float opacityAt(double distance, float range) {
        if (range <= 0.0F) return 0.0F;
        float d = (float) distance;
        return smoothstep((d - 5.0F) / 7.0F) * (1.0F - smoothstep((d - range * 0.8F) / (range * 0.2F)));
    }

    private static float smoothstep(float value) {
        value = Math.clamp(value, 0.0F, 1.0F);
        return value * value * (3.0F - 2.0F * value);
    }

    /**
     * "Only behind rock" support: a chunk's walls are hidden while the camera can see into
     * them directly, so the cave you are in stays vanilla and only caves behind rock light up.
     */
    private static boolean hasLineOfSight(MinecraftClient client, Vec3d camera, double x, double y, double z) {
        Vec3d target = new Vec3d(x, Math.min(y, 320), z);
        if (camera.squaredDistanceTo(target) > 96.0 * 96.0) return false;
        var hit = client.world.raycast(new net.minecraft.world.RaycastContext(
                camera, target,
                net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE, client.player));
        return hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS;
    }

    private static double square(double value) {
        return value * value;
    }
}
