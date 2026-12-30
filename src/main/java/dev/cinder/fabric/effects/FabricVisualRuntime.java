package dev.cinder.fabric.effects;

import dev.cinder.visuals.RenderOptimizerModule;
import dev.cinder.visuals.AnimationsModule;
import dev.cinder.visuals.InspectModule;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import dev.cinder.visuals.TimeChangerModule;
import dev.cinder.visuals.ParticleMultiplierModule;
import net.minecraft.util.Hand;
import dev.cinder.visuals.LowFireModule;
import dev.cinder.visuals.FullbrightModule;
import dev.cinder.visuals.ItemPhysicsModule;
import dev.cinder.visuals.ItemEspModule;
import dev.cinder.visuals.EnchantmentShaderModule;
import dev.cinder.visuals.FireModule;
import dev.cinder.visuals.BackAccessoriesModule;
import dev.cinder.visuals.HandShaderModule;
import dev.cinder.visuals.AmbienceModule;
import dev.cinder.visuals.KillEffectModule;
import dev.cinder.visuals.ShieldEffectsModule;
import dev.cinder.visuals.TotemAnimationModule;
import dev.cinder.visuals.TargetRendererModule;
import dev.cinder.visuals.VisualContext;
import dev.cinder.visuals.VisualContext.EntityState;
import dev.cinder.visuals.VisualContext.Kind;
import dev.cinder.visuals.VisualContext.PlayerState;
import dev.cinder.visuals.VisualContext.Vec3;
import dev.cinder.visuals.VisualEvent;
import dev.cinder.visuals.VisualEvent.Type;
import dev.cinder.visuals.VisualRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class FabricVisualRuntime {
    private static FabricVisualRuntime instance;
    // Fabric tick events cannot unregister listeners. Register a single callback
    // that resolves the CURRENT runtime rather than capturing a retired module.
    private static boolean clientHooksRegistered;
    private final VisualRegistry registry;
    private final dev.cinder.basefinding.cave.CaveAnalyzerModule caveAnalyzer;
    private final dev.cinder.visuals.FpsOptimizer fpsOptimizer;
    private final dev.cinder.visuals.FpsOptimizer.ScanTask[] scanTasks;

    public static dev.cinder.visuals.FpsOptimizer fpsOptimizer() {
        return instance == null ? null : instance.fpsOptimizer;
    }
    public static void effectFrustum(net.minecraft.client.render.Frustum frustum) {
        if (instance != null) instance.renderer.frustum = instance.fpsOptimizer.culling() ? frustum : null;
    }

    private dev.cinder.basefinding.render.Render3D baseFindingRenderer; private final dev.cinder.basefinding.parity.compat.LegacyBridge legacyParity;
    private final WorldEffectsRenderer renderer = new WorldEffectsRenderer();
    private final WaterShoreFoam waterFoam = new WaterShoreFoam();
    private final BufferAllocator labelAllocator = new BufferAllocator(4096);
    private final VertexConsumerProvider.Immediate itemLabels = VertexConsumerProvider.immediate(labelAllocator);
    private final Map<Integer, Integer> totemPops = new HashMap<>();
    private ClientWorld world;
    private Entity attacked;
    private long attackedAt;
    private int maxLines;
    private int maxLabels;
    private int maxFoamEdges;
    private int hurtCameraCancels;
    private int suppressedBounces;
    private int lastTotemDuration;
    private boolean wasGrounded;
    private long lastCameraSample;
    private float lastCameraYaw;
    private float cameraSwayImpulse;
    private long landingAt = Long.MIN_VALUE;
    private final Map<Integer, Long> pearlContacts = new HashMap<>();
    private record PearlContact(Vec3d position, long at) {}
    private record LocalRelocation(Vec3d before, Vec3d after, long at) {}
    private static final long PEARL_CORRELATION_MS = 700;
    private final java.util.ArrayDeque<PearlContact> ownedPearlContacts = new java.util.ArrayDeque<>();
    private LocalRelocation relocation;
    private ClientWorld dimensionArrivalWorld;
    private Vec3d dimensionArrivalPosition;
    private long dimensionArrivalDeadline;
    private int pearlRelocations;
    private int dimensionArrivals;

    private final dev.cinder.visuals.PassiveChunkDetector[] passiveDetectors;
    private final dev.cinder.visuals.ExplorationEvidence[] evidenceDetectors;
    private final dev.cinder.visuals.STapModule sprintTap;

    private final dev.cinder.visuals.WTapModule forwardTap;

    public static dev.cinder.visuals.WTapModule forwardTap() {
        return instance == null ? null : instance.forwardTap;
    }

    public static dev.cinder.visuals.STapModule sprintTap() {
        return instance == null ? null : instance.sprintTap;
    }

    public FabricVisualRuntime(VisualRegistry registry) {
        caveAnalyzer = (dev.cinder.basefinding.cave.CaveAnalyzerModule) registry.get("cave_analyzer");
        sprintTap = (dev.cinder.visuals.STapModule) registry.get("stap");
        forwardTap = (dev.cinder.visuals.WTapModule) registry.get("wtap");
        this.registry = registry; legacyParity = new dev.cinder.basefinding.parity.compat.LegacyBridge(registry);
        passiveDetectors = new dev.cinder.visuals.PassiveChunkDetector[] {
            (dev.cinder.visuals.PassiveChunkDetector) registry.get("block_esp"),
            (dev.cinder.visuals.PassiveChunkDetector) registry.get("suspicious_esp"),
            (dev.cinder.visuals.PassiveChunkDetector) registry.get("light_debug"),
            (dev.cinder.visuals.PassiveChunkDetector) registry.get("block_notifier"),
        };
        evidenceDetectors = new dev.cinder.visuals.ExplorationEvidence[] {
            (dev.cinder.visuals.ExplorationEvidence) registry.get("chunk_scanner"),
            (dev.cinder.visuals.ExplorationEvidence) registry.get("activity_chunks"),
        };
        fpsOptimizer = (dev.cinder.visuals.FpsOptimizer) registry.get("fps_optimizer");
        scanTasks = new dev.cinder.visuals.FpsOptimizer.ScanTask[] {
            (client, deadline) -> dev.cinder.visuals.BaseFinderModule.update(client, registry, deadline),
        };
        instance = this;
        if (!clientHooksRegistered) {
            // Do not capture the constructor's module: stop() can retire this runtime.
            // Fabric has no tick-listener unregister, so resolve the live instance each tick.
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.START_CLIENT_TICK
                    .register(client -> {
                        var active = sprintTap();
                        if (active != null) active.onTick(client);
                        var forward = forwardTap();
                        if (forward != null) forward.onTick(client);
                    });
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
                var active = instance;
                if (active != null) active.caveAnalyzer.chunkChanged(level, chunk.getPos().x, chunk.getPos().z);
            });
            clientHooksRegistered = true;
        }
        BackAccessoriesFeature.register();
        AmbienceWaterRenderer.register();
        PlacedFireRenderer.register();
        for (var module : registry.all()) {
            module.setDisableListener(() -> renderer.clear(module.id()));
        }
        var targetOutline = new TargetBlockOutline();
        WorldRenderEvents.START_MAIN.register(frame -> {
            sampleCameraMotion(MinecraftClient.getInstance());
            if (frame.worldState().outlineRenderState == null) targetOutline.clear();
        });
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((frame, state) -> instance != this ||
                targetOutline.draw(frame, state, (dev.cinder.visuals.BlockEffectsModule) registry.get("block_effects")));
        WorldRenderEvents.AFTER_ENTITIES.register(frame -> {
            var client = MinecraftClient.getInstance();
            if (client.world == null || client.player == null || client.world != world || !hasWorldEffect()) return;
            float partialTick = client.getRenderTickCounter().getTickProgress(false);
            VisualContext context = context(client, partialTick, needsEntities());
            if (registry.get("target_renderer") instanceof TargetRendererModule target && target.enabled()) {
                Entity lookedAt = client.crosshairTarget instanceof EntityHitResult hit ? hit.getEntity() : null;
                target.targetEntityId = lookedAt instanceof LivingEntity living && living.isAlive() ? living.getId() : -1;
            }
            renderer.time(context.nowMs());
            renderer.beginFrame(frame, context.camera());
            try {
                registry.frame(context, renderer);
                drawBlockingShields(client, partialTick, context.camera());
                renderer.drawTransient();
                maxLines = Math.max(maxLines, renderer.lineCount());
                maxLabels = Math.max(maxLabels, renderer.labelCount());
            } finally {
                renderer.endFrame();
            }
        });
        WorldRenderEvents.END_MAIN.register(frame -> {
            var client = MinecraftClient.getInstance();
            if (client.world != world || world == null || client.player == null) return;
            float partialTick = client.getRenderTickCounter().getTickProgress(false);
            var camera = client.gameRenderer.getCamera();
            legacyParity.render(client);
            if (camera.getSubmersionType() != net.minecraft.block.enums.CameraSubmersionType.WATER) {
                maxFoamEdges = Math.max(maxFoamEdges, waterFoam.draw(frame.matrices().peek(),
                        camera.getCameraPos(), world.getTime() + (double) partialTick, ambience()));
            }
            if (enabled("item_esp")) drawItemLabels(client, frame.matrices(), partialTick);
        });
        AttackEntityCallback.EVENT.register((player, source, hand, entity, hit) -> {
            var client = MinecraftClient.getInstance();
            if (source == world && player == client.player && !player.isSpectator()) {
                attacked = entity;
                attackedAt = now();
                emit(Type.HIT, point(entity).add(0, entity.getHeight() * 0.55, 0), entity.getId());
            }
            return ActionResult.PASS;
        });
        AttackBlockCallback.EVENT.register((player, source, hand, block, face) -> {
            var client = MinecraftClient.getInstance();
            if (source == world && player == client.player && !player.isSpectator()) {
                emit(Type.BLOCK_MINE, new Vec3(block.getX(), block.getY(), block.getZ()), -1);
            }
            return ActionResult.PASS;
        });
    }

    public static dev.cinder.visuals.FlyModule fly() {
        return instance == null ? null : (dev.cinder.visuals.FlyModule) instance.registry.get("fly");
    }

    public static dev.cinder.visuals.ReachModule reach() {
        return instance == null ? null : (dev.cinder.visuals.ReachModule) instance.registry.get("reach");
    }

    public static dev.cinder.visuals.TridentBoostModule tridentBoost() {
        return instance == null ? null : (dev.cinder.visuals.TridentBoostModule) instance.registry.get("trident_boost");
    }

    public static void observeBlockChange(net.minecraft.client.world.ClientWorld observed,
            net.minecraft.util.math.BlockPos pos, net.minecraft.block.BlockState old, net.minecraft.block.BlockState next) {
        var runtime = instance;
        var client = MinecraftClient.getInstance();
        if (runtime == null || !client.isOnThread() || runtime.world != observed || client.world != observed) return;
        if (old != next) {
            runtime.legacyParity.onBlockUpdate(pos, old, next);
            prioritizeBaseFinderChunk(pos.getX() >> 4, pos.getZ() >> 4, false);
            dev.cinder.basefinding.cave.CaveSus.onBlockChanged(pos, old, next);
        }
    }

    public static void prioritizeBaseFinderChunk(int x, int z, boolean loaded) {
        var runtime = instance;
        var client = MinecraftClient.getInstance();
        if (runtime == null || !client.isOnThread() || runtime.world != client.world) return;
        if (client.world != null) runtime.caveAnalyzer.chunkChanged(client.world, x, z);
        if (loaded && client.world != null) {
            var chunk = client.world.getChunkManager().getChunk(x, z, net.minecraft.world.chunk.ChunkStatus.FULL, false);
            if (chunk != null) {
                runtime.legacyParity.onChunkLoad(chunk);
            }
        }
        dev.cinder.visuals.BaseFinderModule.prioritizeChunk(runtime.registry, x, z);
        for (var detector : runtime.evidenceDetectors) { if (dev.cinder.basefinding.parity.compat.LegacyBridge.owns(detector.id())) continue;
            if (detector instanceof dev.cinder.visuals.ExplorationEvidence.ChunkScanner scanner) {
                if (loaded) scanner.chunkArrived(x, z);
            } else if (!(detector instanceof dev.cinder.visuals.ExplorationEvidence.ActivityChunks) || loaded) detector.prioritize(x, z);
        }
        for (var detector : runtime.passiveDetectors) { if (dev.cinder.basefinding.parity.compat.LegacyBridge.owns(detector.id())) continue;
            if (loaded || detector instanceof dev.cinder.visuals.PassiveChunkDetector.BlockEsp
                    || detector instanceof dev.cinder.visuals.PassiveChunkDetector.SuspiciousEsp)
                detector.prioritize(x, z);
        }
    }

    public static dev.cinder.visuals.ActivityDetectors.MotionScanner motionScanner() {
        return null; // native MotionScanner receives applied packets through ParityPacketEventsMixin
    }

    public static dev.cinder.visuals.ExplorationEvidence.ActivityInspector activityInspector() {
        return null; // native ActivityInspector receives world events through LegacyBridge
    }

    public void tick(MinecraftClient client) {
        fpsOptimizer.updateOptions(client);
        var flight = fly();
        if (flight != null) flight.update(client);
        HandShaderRenderer.tick(client);
        AmbienceModule settings = client.world != null ? ambience() : null;
        waterFoam.tick(client.world, client.player == null ? null :
                net.minecraft.util.math.BlockPos.ofFloored(client.gameRenderer.getCamera().getCameraPos()), settings);
        boolean refreshTerrain = AmbienceWaterRenderer.update(settings);
        refreshTerrain |= PlacedFireRenderer.update(client.world != null ? customFire() : null);
        if (refreshTerrain && client.world != null) client.worldRenderer.reload();
        if (world != client.world) {
            world = client.world;
            dev.cinder.expansion.source.ItemAuraRenderer.release();
            dev.cinder.basefinding.parity.util.ShaderOverlay.close();
            dev.cinder.fabric.ui.CinderNotifications.updateWorld(world);
            registry.reset();
            dev.cinder.visuals.SneakInputCoordinator.reset();
            dev.cinder.visuals.BaseFinderModule.resetIndex(registry);
            if (world == null) AttackInputTracker.resetTick();
            renderer.clear();
            totemPops.clear();
            attacked = null;
            ownedPearlContacts.clear();
            pearlContacts.clear();
            relocation = null;
            wasGrounded = client.player != null && client.player.isOnGround();
            landingAt = Long.MIN_VALUE;
            lastCameraSample = 0;
            cameraSwayImpulse = 0;
            if (world != dimensionArrivalWorld) clearDimensionArrival();
        }
        if (client.world == null || client.player == null || client.currentScreen != null ||
                !client.player.isOnGround() || client.options.jumpKey.isPressed()) {
            dev.cinder.visuals.SneakInputCoordinator.release(registry.get("safe_walk"));
            dev.cinder.visuals.SneakInputCoordinator.release(registry.get("bridger"));
        }
        if (client.world == null || client.player == null || client.currentScreen != null)
            registry.get("bridger").clear();
        legacyParity.tick(client); if (world == null || client.player == null) {
            attacked = null;
            return;
        }
        fpsOptimizer.scan(client, scanTasks);
        ((dev.cinder.visuals.WeatherNotifierModule) registry.get("weather_notifier")).update(client);
        ((dev.cinder.visuals.CoordSnapperModule) registry.get("coord_snapper")).update(client);
        ((dev.cinder.visuals.TrajectoryPreviewModule) registry.get("trajectory_preview")).update(client);
        updateRelocations(client);
        boolean grounded = client.player.isOnGround();
        if (!wasGrounded && grounded) landingAt = now();
        wasGrounded = grounded;
        boolean sampleTickEntities = enabled("jump_circles") || enabled("trails") || enabled("item_physics");
        VisualContext context = context(client, 1f, sampleTickEntities);
        renderer.time(context.nowMs());
        if (attacked != null) {
            if (context.nowMs() - attackedAt > 3000 || attacked.isRemoved()) {
                attacked = null;
            } else if (attacked instanceof LivingEntity living && living.isDead()) {
                if (enabled("kill_effect")) emit(Type.KILL, point(attacked), attacked.getId());
                attacked = null;
            }
        }
        registry.tick(context, renderer);
    }

    private static long now() { return System.nanoTime() / 1_000_000L; }

    /** Vanilla crit and enchanted-hit replication, preserving the original 32-extra/tick cap. */
    public static int extraCritParticles(net.minecraft.particle.ParticleEffect effect) {
        if (instance == null || effect == null) return 0;
        var client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || instance.world != client.world) return 0;
        var mod = (ParticleMultiplierModule) instance.registry.get("particle_multiplier");
        if (mod == null || !mod.enabled()) return 0;
        return mod.extras(effect == net.minecraft.particle.ParticleTypes.CRIT,
                effect == net.minecraft.particle.ParticleTypes.ENCHANTED_HIT,
                client.world.getTime(), client.world);
    }

    private boolean hasWorldEffect() {
        if (enabled("cave_analyzer") || enabled("cave_sus")) return true;
        if (enabled("bedrock_void_esp") || enabled("chunk_scanner") || enabled("sus_chunks") || enabled("activity_inspector") || enabled("motion_scanner") || enabled("suspicious_esp") || enabled("block_esp") || enabled("light_debug") || enabled("seed_chunk_finder") || enabled("tunnel_hole_esp") || enabled("chunk_finder") || enabled("light_finder") || enabled("trajectory_preview") || enabled("block_entity_finder") || enabled("storage_finder") || enabled("spawner_beam") || enabled("block_survey") || enabled("light_survey") || enabled("shaft_survey")) return true;
        return enabled("jump_circles") || enabled("trails") || enabled("block_effects") || enabled("hit_effect")
                || enabled("item_esp") || enabled("name_tags") || enabled("target_renderer") || enabled("kill_effect")
                || enabled("projectile_effects") || enabled("weather") || enabled("shield_effects")
                || enabled("teleport_effects") || enabled("item_physics") || enabled("tracers")
                || enabled("breadcrumbs") || enabled("player_esp") || enabled("tnt_timer") || enabled("aim_assist");
    }

    private boolean needsEntities() {
        return enabled("name_tags") || enabled("target_renderer") || enabled("projectile_effects")
            || (registry.get("player_esp") instanceof dev.cinder.visuals.PlayerEspModule esp
                && esp.enabled() && esp.mode == dev.cinder.visuals.PlayerEspModule.Mode.WIREFRAME);
    }

    private record LabelBounds(float left, float right, float bottom, float top) {
        boolean intersects(LabelBounds other) {
            return left < other.right && right > other.left && bottom < other.top && top > other.bottom;
        }
    }

    private static void shutdownStep(String name, Runnable step) {
        try { step.run(); }
        catch (RuntimeException failure) {
            dev.cinder.fabric.CinderLog.warn("shutdown", "Cleanup failed: " + name, failure);
        }
    }

    public static void stop() {
        var runtime = instance;
        if (runtime == null) return;
        var options = MinecraftClient.getInstance().options;
        try {
            if (dev.cinder.visuals.FreecamModule.instance != null)
                shutdownStep("Freecam", () -> dev.cinder.visuals.FreecamModule.instance.clear());
            shutdownStep("FPS Optimizer", () -> runtime.fpsOptimizer.restore(options));
            shutdownStep("Dropdown fonts and icons", dev.cinder.dropdown.client.render.FontManager::shutdown);
            shutdownStep("HUD text pages", dev.cinder.basefinding.parity.gui.CrispText::close);
            shutdownStep("Hand Shader", HandShaderRenderer::stop);
            shutdownStep("Item Aura", dev.cinder.expansion.source.ItemAuraRenderer::release);
            shutdownStep("ShaderOverlay", dev.cinder.basefinding.parity.util.ShaderOverlay::close);
            shutdownStep("Backdrop", () -> dev.cinder.basefinding.parity.gui.Backdrop.close(MinecraftClient.getInstance()));
            if (runtime.sprintTap != null) shutdownStep("SprintTap", runtime.sprintTap::clear);
            if (runtime.forwardTap != null) shutdownStep("ForwardTap", runtime.forwardTap::clear);
            shutdownStep("Label allocator", runtime.labelAllocator::close);
            shutdownStep("Cave Analyzer", runtime.registry.get("cave_analyzer")::clear);
            shutdownStep("Cave Sus",
                    ((dev.cinder.basefinding.cave.CaveSus) runtime.registry.get("cave_sus"))::release);
            shutdownStep("Light worker", () -> runtime.registry.get("light_debug").clear());
            shutdownStep("Imported module lifecycle", runtime.legacyParity::close);
            shutdownStep("Chunk scheduler", dev.cinder.basefinding.parity.util.ChunkScanner::stopAll);
            shutdownStep("Sneak input", dev.cinder.visuals.SneakInputCoordinator::reset);
            shutdownStep("Glint option restore retry", dev.cinder.expansion.ExpansionBridge::retryGlintRestore);
            shutdownStep("Optimizer restore retry", () -> runtime.fpsOptimizer.restore(options));
            // Persist only after all temporary option owners have attempted restoration.
            shutdownStep("Vanilla options", options::write);
        } finally { instance = null; }
    }

    private void drawItemLabels(MinecraftClient client, MatrixStack matrices, float progress) {
        var settings = (ItemEspModule) registry.get("item_esp");
        if (!settings.enabled() || settings.limit <= 0 || settings.scale <= 0f || settings.maxDistance <= 0f ||
                (settings.customColor >>> 24) == 0) return;
        double range = Math.min(settings.maxDistance, 224);
        var camera = client.gameRenderer.getCamera();
        var eye = camera.getCameraPos();
        var bounds = new Box(eye.x - range, eye.y - range, eye.z - range,
                eye.x + range, eye.y + range, eye.z + range);
        var items = world.getEntitiesByClass(ItemEntity.class, bounds, item ->
                !item.getStack().isEmpty() && item.getLerpedPos(progress).squaredDistanceTo(eye) <= range * range);
        items.sort(Comparator.comparingDouble((ItemEntity item) -> item.squaredDistanceTo(eye))
                .thenComparingInt(ItemEntity::getId));
        int labels = 0;
        float scale = .025f * Math.clamp(settings.scale, .15f, 5f);
        var used = new ArrayList<LabelBounds>();
        var clip = new Vector4f();
        var up = camera.getRotation().transform(new Vector3f(0, 1, 0));
        for (ItemEntity item : items) {
            if (labels >= Math.min(settings.limit, 128)) break;
            var position = item.getLerpedPos(progress).add(0, item.getHeight() + .52, 0);
            if (!EspScreenRenderer.projectLabel(world, position, clip)) continue;
            String name = item.getStack().getName().getString();
            float labelX = clip.x / clip.w;
            float labelY = clip.y / clip.w;
            float pixelX = scale * EspScreenRenderer.projectionX() / clip.w;
            float pixelY = scale * EspScreenRenderer.projectionY() / clip.w;
            float halfWidth = (client.textRenderer.getWidth(name) / 2f + 2) * pixelX;
            float height = (client.textRenderer.fontHeight + 3) * pixelY;
            if (labelX + halfWidth < -1 || labelX - halfWidth > 1 || labelY < -1 || labelY - height > 1) continue;
            float top = labelY;
            for (int attempt = 0; attempt < 5; attempt++) {
                var box = new LabelBounds(labelX - halfWidth, labelX + halfWidth, top - height, top);
                if (box.top() > 1) break;
                if (used.stream().anyMatch(box::intersects)) {
                    top += height;
                    continue;
                }
                double shift = (top - labelY) * scale / pixelY;
                var anchor = position.add(up.x * shift, up.y * shift, up.z * shift);
                WorldEffectsRenderer.drawLabel(matrices, itemLabels, vec(anchor), vec(eye), name, scale,
                        settings.customColor, settings.background, net.minecraft.client.font.TextRenderer.TextLayerType.SEE_THROUGH);
                used.add(box);
                labels++;
                break;
            }
        }
        itemLabels.draw();
        maxLabels = Math.max(maxLabels, labels);
    }

    public static EnchantmentShaderModule itemEnchants() {
        if (instance == null) return null;
        var module = (EnchantmentShaderModule) instance.registry.get("enchantment_shader");
        return module.enabled() ? module : null;
    }

    public static FireModule customFire() {
        if (instance == null) return null;
        var module = (FireModule) instance.registry.get("fire");
        return module.enabled() ? module : null;
    }

    public static BackAccessoriesModule backAccessories() {
        if (instance == null) return null;
        var module = (BackAccessoriesModule) instance.registry.get("back_accessories");
        return module.enabled() ? module : null;
    }

    public static HandShaderModule handShader() {
        if (instance == null) return null;
        var module = (HandShaderModule) instance.registry.get("hand_shader");
        return module.enabled() ? module : null;
    }

    public static AmbienceModule ambience() {
        if (instance == null) return null;
        var module = (AmbienceModule) instance.registry.get("ambience");
        return module.enabled() ? module : null;
    }

    private boolean enabled(String id) { return registry.get(id).enabled(); }

    public static boolean hideVanillaNameTags() {
        if (instance == null) return false;
        var client = MinecraftClient.getInstance();
        var module = (dev.cinder.visuals.NameTagsModule) instance.registry.get("name_tags");
        return module != null && module.enabled() && module.hideVanillaNameTags &&
            client.world != null && client.player != null && instance.world == client.world;
    }

    public static dev.cinder.visuals.PlayerEspModule espModule() {
        return instance == null ? null : (dev.cinder.visuals.PlayerEspModule) instance.registry.get("player_esp");
    }

    public static int espGlowColor(Entity entity) {
        if (instance == null || !(entity instanceof PlayerEntity player)) return 0;
        var client = MinecraftClient.getInstance();
        var esp = (dev.cinder.visuals.PlayerEspModule) instance.registry.get("player_esp");
        if (!esp.enabled() || esp.mode != dev.cinder.visuals.PlayerEspModule.Mode.GLOW ||
            client.player == null || client.world == null || entity == client.player || entity.isRemoved() ||
            (!esp.invisible && player.isInvisible() && !player.isGlowing()) ||
            instance.world != client.world || entity.squaredDistanceTo(client.player) > Math.pow(Math.clamp(esp.distance, 1, 224), 2)) return 0;
        return esp.colorFor(player) | 0xFF000000;
    }

    public static int placementDelay(net.minecraft.item.ItemStack stack, int current) {
        if (instance == null || current != 4) return current;
        var client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || client.currentScreen != null) return current;
        var server = client.getServer();
        var fastUse = (dev.cinder.visuals.FastUseModule) instance.registry.get("fast_use");
        if (server != null && !server.isRemote()
                && fastUse.appliesTo(stack, client.player.getOffHandStack())) return 0;
        if (stack.isEmpty()) return current;
        var fastPlace = (dev.cinder.visuals.FastPlaceModule) instance.registry.get("fast_place");
        // FastPlace handles blocks, existing projectiles and optionally XP bottles.
        int adjusted = fastPlace.adjustedCooldown(stack, current);
        // The former Fabric Right Clicker directly repeated interactBlock/interactItem,
        // potentially racing the vanilla use input. Let vanilla perform the ONE use,
        // and configure only its subsequent local cooldown using the Forge settings.
        var rightClicker = (dev.cinder.visuals.RightClickerModule) instance.registry.get("right_clicker");
        var autoPlace = (dev.cinder.visuals.AutoPlaceModule) instance.registry.get("auto_place");
        return rightClicker.vanillaRepeatCooldown(client, stack, adjusted, fastPlace.enabled(), autoPlace.enabled());
    }

    public static float itemSlowdown(float vanilla) {
        if (instance == null) return vanilla;
        var mod = (dev.cinder.visuals.NoSlowModule) instance.registry.get("no_slow");
        return mod.enabled() ? 1f - Math.clamp(mod.slowPercent, 0, 100) / 100f : vanilla;
    }

    public static boolean safeWalk(net.minecraft.entity.player.PlayerEntity player) {
        if (instance == null) return false;
        var client = MinecraftClient.getInstance();
        var mod = (dev.cinder.visuals.SafeWalkModule) instance.registry.get("safe_walk");
        return mod.enabled() && player == client.player && client.world != null && client.currentScreen == null &&
            !player.isSpectator() && (!mod.blocksOnly || player.getMainHandStack().getItem() instanceof net.minecraft.item.BlockItem) &&
            (!mod.lookDown || (player.getPitch() >= Math.min(mod.minimumPitch, mod.maximumPitch) && player.getPitch() <= Math.max(mod.minimumPitch, mod.maximumPitch))) &&
            (!mod.backwardOnly || client.options.backKey.isPressed());
    }

    public static boolean safeWalkEnabled() {
        return instance != null && instance.registry.get("safe_walk").enabled();
    }

    public static void recordVanillaUse() {
        var client = MinecraftClient.getInstance();
        if (instance != null && client.world != null)
            ((dev.cinder.visuals.AutoPlaceModule) instance.registry.get("auto_place")).vanillaUse(client.world.getTime());
    }

    public static boolean autoJumpInput(boolean forward,boolean back,boolean left,boolean right,boolean jump,boolean sneak,boolean sprint) {
        if(instance==null)return false;
        return ((dev.cinder.visuals.AutoJumpModule)instance.registry.get("auto_jump"))
                .request(MinecraftClient.getInstance(),forward,back,left,right,jump,sneak,sprint);
    }

    public static void updateBridgerInput(boolean forward, boolean back, boolean left, boolean right, boolean physicalSneak) {
        if (instance != null) ((dev.cinder.visuals.BridgerModule) instance.registry.get("bridger"))
                .updateInput(forward, back, left, right, physicalSneak);
    }

    /**
     * Request real sneaking only when a moving foot is about to leave supported ground.
     * This is evaluated before KeyboardInput builds PlayerInput; it never presses the
     * physical sneak key, and the request is cleared immediately when any guard fails.
     */
    public static void updateSafeWalkSneak(boolean forward, boolean back, boolean left, boolean right) {
        if (instance == null) return;
        var mod = (dev.cinder.visuals.SafeWalkModule) instance.registry.get("safe_walk");
        var client = MinecraftClient.getInstance();
        var player = client.player;
        boolean request = false;
        if (mod.enabled() && mod.autoSneak && player != null &&
                safeWalk(player) && player.isOnGround() && !client.options.jumpKey.isPressed()) {
            double sideways = (right ? 1.0 : 0.0) - (left ? 1.0 : 0.0);
            double forwardInput = (forward ? 1.0 : 0.0) - (back ? 1.0 : 0.0);
            double length = Math.hypot(sideways, forwardInput);
            if (length > 0) {
                double yaw = Math.toRadians(player.getYaw());
                double dx = (sideways * Math.cos(yaw) - forwardInput * Math.sin(yaw)) / length;
                double dz = (sideways * Math.sin(yaw) + forwardInput * Math.cos(yaw)) / length;
                // Sample a small patch immediately in front of the player's feet.
                // A block's actual collision shape is used, not just its air state.
                double reach = player.getWidth() * 0.5 + 0.14;
                double x = player.getX() + dx * reach;
                double z = player.getZ() + dz * reach;
                double y = player.getY();
                var footProbe = new net.minecraft.util.math.Box(
                    x - 0.055, y - 0.48, z - 0.055,
                    x + 0.055, y - 0.005, z + 0.055);
                request = !client.world.getBlockCollisions(player, footProbe).iterator().hasNext();
            }
        }
        dev.cinder.visuals.SneakInputCoordinator.setRequested(mod, request);
    }

    public static double attackSpeedMultiplier(net.minecraft.entity.player.PlayerEntity player) {
        if (instance == null || player != MinecraftClient.getInstance().player) return 0.6;
        var mod = (dev.cinder.visuals.KeepSprintModule) instance.registry.get("keep_sprint");
        return mod.enabled() ? 1.0 - Math.clamp(mod.slowPercent, 0, 100) / 100.0 : 0.6;
    }

    public static boolean stopSprintAfterAttack(net.minecraft.entity.player.PlayerEntity player) {
        if (instance == null || player != MinecraftClient.getInstance().player) return true;
        var mod = (dev.cinder.visuals.KeepSprintModule) instance.registry.get("keep_sprint");
        return !mod.enabled() || mod.stopSprint;
    }

    private VisualContext context(MinecraftClient client, float progress, boolean includeEntities) {
        var player = client.player;
        var camera = vec(client.gameRenderer.getCamera().getCameraPos());
        PlayerState self = new PlayerState(point(player), vec(player.getVelocity()), player.isOnGround(), player.getYaw(),
                player.getPitch(), 0, (float) player.getVelocity().horizontalLength());
        List<EntityState> entities = includeEntities ? entities(client, camera, progress) : List.of();
        return new VisualContext(now(), progress, camera, self, entities);
    }

    private List<EntityState> entities(MinecraftClient client, Vec3 camera, float progress) {
        List<EntityState> entries = new ArrayList<>();
        for (Entity entity : world.getEntities()) {
            if (entity == client.player || entity.isRemoved() || point(entity).distanceSq(camera) > 224 * 224) continue;
            Kind kind = kind(entity);
            if (kind == Kind.OTHER && !(client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == entity)) continue;
            Vec3 position = vec(entity.getLerpedPos(progress));
            String name = entity instanceof ItemEntity item ? item.getStack().getName().getString() : entity.getName().getString();
            if (entity instanceof PlayerEntity onlinePlayer) {
                name = IdentityCosmeticRuntime.name(onlinePlayer, onlinePlayer.getName(), IdentityCosmeticRuntime.Context.Nametag).getString();
            }
            float health = entity instanceof LivingEntity living ? living.getHealth() : 0;
            float maxHealth = entity instanceof LivingEntity living ? living.getMaxHealth() : 0;
            boolean shield = entity instanceof LivingEntity living && living.isUsingItem() && living.getActiveItem().isOf(Items.SHIELD);
            entries.add(new EntityState(entity.getId(), kind, position, vec(entity.getLastRenderPos()), vec(entity.getVelocity()),
                    name, health, maxHealth, totemPops.getOrDefault(entity.getId(), 0), false, shield, entity.isOnGround(),
                    entity instanceof ProjectileEntity projectile && projectile.getOwner() == client.player));
            if (entries.size() >= 512) break;
        }
        return entries;
    }

    private static Kind kind(Entity entity) {
        if (entity instanceof PlayerEntity) return Kind.PLAYER;
        if (entity instanceof ItemEntity) return Kind.ITEM;
        if (!(entity instanceof ProjectileEntity)) return Kind.OTHER;
        var type = entity.getType();
        if (type == net.minecraft.entity.EntityType.ENDER_PEARL) return Kind.PEARL;
        if (type == net.minecraft.entity.EntityType.ARROW || type == net.minecraft.entity.EntityType.SPECTRAL_ARROW) return Kind.ARROW;
        if (type == net.minecraft.entity.EntityType.FIREWORK_ROCKET) return Kind.ROCKET;
        if (type == net.minecraft.entity.EntityType.WIND_CHARGE || type == net.minecraft.entity.EntityType.BREEZE_WIND_CHARGE) return Kind.WIND_CHARGE;
        return Kind.PROJECTILE;
    }

    private void emit(Type type, Vec3 pos, int entityId) {
        var client = MinecraftClient.getInstance();
        if (world == null || client.world != world || client.player == null) return;
        if (!(type == Type.HIT && enabled("target_hud")) && !hasWorldEffect()) return;
        var context = context(client, 1f, false);
        renderer.time(context.nowMs());
        registry.event(new VisualEvent(type, pos, null, entityId, context.nowMs()), context, renderer);
    }

    private static Vec3 point(Entity entity) { return new Vec3(entity.getX(), entity.getY(), entity.getZ()); }
    private static Vec3 vec(Vec3d vector) { return new Vec3(vector.x, vector.y, vector.z); }

    public static void explosion(Vec3d pos) {
        if (instance != null && instance.enabled("block_effects")) instance.emit(Type.EXPLOSION, vec(pos), -1);
    }

    public static void blockPlaced(net.minecraft.util.math.BlockPos pos) {
        if (instance != null && instance.enabled("block_effects")) {
            instance.emit(Type.BLOCK_PLACE, new Vec3(pos.getX(), pos.getY(), pos.getZ()), -1);
        }
    }

    public static void blockBroken(net.minecraft.util.math.BlockPos pos) {
        if (instance != null && instance.enabled("block_effects")) {
            instance.emit(Type.BLOCK_BREAK, new Vec3(pos.getX(), pos.getY(), pos.getZ()), -1);
        }
    }

    public static void totem(Entity entity) {
        if (instance == null || entity == null) return;
        if (instance.totemPops.size() >= 256) instance.totemPops.clear();
        instance.totemPops.merge(entity.getId(), 1, Integer::sum);
        if (instance.enabled("hit_effect")) instance.emit(Type.TOTEM_POP, point(entity).add(0, 1, 0), entity.getId());
    }

    private void drawBlockingShields(MinecraftClient client, float progress, Vec3 camera) {
        var module = (ShieldEffectsModule) registry.get("shield_effects");
        if (!module.enabled() || !module.blockingSurface || module.intensity <= 0) return;
        for (var player : world.getPlayers()) {
            if ((player == client.player ? !module.self : !module.otherPlayers) ||
                    !player.isAlive() || !player.isBlocking() || point(player).distanceSq(camera) > module.distance * module.distance) {
                continue;
            }
            Vec3 forward = vec(player.getRotationVec(progress));
            double yaw = Math.toRadians(player.getYaw(progress));
            Vec3 across = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
            Vec3 center = vec(player.getLerpedPos(progress)).add(0, player.getStandingEyeHeight() - .37, 0)
                    .add(forward.mul(.72));
            Vec3 left = center.sub(across.mul(.33));
            Vec3 right = center.add(across.mul(.33));
            float alpha = Math.clamp(module.intensity * .72f, 0, 1);
            renderer.line(left.add(0, .37, 0), right.add(0, .37, 0), .06f, 0xff65dfff, alpha);
            renderer.line(left.add(0, .37, 0), left.add(0, -.26, 0), .06f, 0xff65dfff, alpha);
            renderer.line(right.add(0, .37, 0), right.add(0, -.26, 0), .06f, 0xff65dfff, alpha);
            renderer.line(left.add(0, -.26, 0), center.add(0, -.42, 0), .06f, 0xff65dfff, alpha);
            renderer.line(right.add(0, -.26, 0), center.add(0, -.42, 0), .06f, 0xff65dfff, alpha);
        }
    }

    public static void shieldAt(Vec3d location, boolean broken) {
        if (instance == null || instance.world == null || !instance.enabled("shield_effects")) return;
        PlayerEntity match = null;
        for (var player : instance.world.getPlayers()) {
            if (player.getEntityPos().squaredDistanceTo(location) > .75 * .75 ||
                    (!broken && !player.isBlocking())) continue;
            if (match != null) return;
            match = player;
        }
        if (match != null) shield(match.getId(), broken);
    }

    public static void shield(int entityId, boolean broken) {
        if (instance == null || instance.world == null || !instance.enabled("shield_effects")) return;
        var entity = instance.world.getEntityById(entityId);
        if (!(entity instanceof PlayerEntity)) return;
        var module = (ShieldEffectsModule) instance.registry.get("shield_effects");
        boolean local = entity == MinecraftClient.getInstance().player;
        if (local ? !module.self : !module.otherPlayers) return;
        instance.emit(broken ? Type.SHIELD_BREAK : Type.SHIELD_BLOCK,
                point(entity).add(vec(entity.getRotationVector()).mul(0.55)).add(0, 1.1, 0), entityId);
    }

    public static void pickup(int entityId, int collectorId) {
        if (instance == null || instance.world == null || !instance.enabled("item_physics")) return;
        var entity = instance.world.getEntityById(entityId);
        var client = MinecraftClient.getInstance();
        if (client.player != null && collectorId == client.player.getId() && entity instanceof ItemEntity) {
            instance.emit(Type.ITEM_PICKUP, point(entity), entityId);
        }
    }

    public static void entityDeath(Entity entity) {
        if (instance == null || !(entity instanceof LivingEntity) || entity.getEntityWorld() != instance.world) return;
        var module = (KillEffectModule) instance.registry.get("kill_effect");
        if (!module.enabled()) return;
        boolean localHit = instance.attacked == entity && now() - instance.attackedAt <= 3000;
        if (localHit) instance.attacked = null;
        if (localHit || module.scope == KillEffectModule.Scope.ALL) {
            instance.emit(Type.KILL, point(entity), entity.getId());
        }
    }

    public static void dimensionChanged(ClientWorld oldWorld, ClientWorld newWorld) {
        if (instance != null && oldWorld != null && newWorld != null && oldWorld != newWorld &&
                !oldWorld.getRegistryKey().equals(newWorld.getRegistryKey()) && instance.enabled("teleport_effects")) {
            instance.dimensionArrivalWorld = newWorld;
            instance.dimensionArrivalPosition = null;
            instance.dimensionArrivalDeadline = now() + 5000;
        }
    }

    public static void pearlCollision(EnderPearlEntity pearl, Vec3d hit) {
        if (instance == null || pearl.getEntityWorld() != instance.world ||
                (!instance.enabled("projectile_effects") && !instance.enabled("teleport_effects"))) return;
        long time = now();
        var contacts = instance.pearlContacts;
        contacts.values().removeIf(previous -> time - previous > 1200);
        if (contacts.containsKey(pearl.getId()) || contacts.size() >= 64) return;
        contacts.put(pearl.getId(), time);
        var player = MinecraftClient.getInstance().player;
        if (player != null && pearl.getOwner() == player && instance.enabled("teleport_effects")) {
            var owned = instance.ownedPearlContacts;
            owned.removeIf(contact -> time - contact.at() > PEARL_CORRELATION_MS);
            if (owned.size() >= 16) owned.removeFirst();
            owned.addLast(new PearlContact(hit, time));
        }
        projectileImpactAt(pearl, vec(hit));
    }

    public static void pearlRemoved(EnderPearlEntity pearl) {
        if (instance == null || pearl.getEntityWorld() != instance.world || instance.pearlContacts.containsKey(pearl.getId()) ||
                (!instance.enabled("projectile_effects") && !instance.enabled("teleport_effects"))) return;
        Vec3d velocity = pearl.getVelocity().add(0, -.045, 0);
        double speed = velocity.length();
        if (speed < .03) return;
        Vec3d start = pearl.getEntityPos();
        Vec3d end = start.add(velocity.multiply(Math.min(3, 2.25 / speed)));
        // The server may remove a pearl before the client processes the final flight tick.
        var contact = instance.world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, pearl));
        if (contact.getType() != HitResult.Type.MISS) pearlCollision(pearl, contact.getPos());
    }

    public static void windBurst(Vec3d center) {
        if (instance == null || instance.world == null) return;
        var client = MinecraftClient.getInstance();
        var module = (dev.cinder.visuals.ProjectileEffectsModule) instance.registry.get("projectile_effects");
        if (!module.enabled() || client.player == null || client.player.getEntityPos().squaredDistanceTo(center) > 96 * 96) return;
        boolean local = false;
        if (module.scope == dev.cinder.visuals.ProjectileEffectsModule.Scope.SELF) {
            var charge = instance.matchProjectile(
                    net.minecraft.entity.projectile.AbstractWindChargeEntity.class, center, 1.25);
            local = charge != null && charge.getOwner() == client.player;
        }
        if (module.accepts(Kind.WIND_CHARGE, local)) instance.emit(Type.PROJECTILE_IMPACT, vec(center), -1);
    }

    public static void experienceBottleSplash(net.minecraft.util.math.BlockPos position) {
        if (instance == null || instance.world == null || !instance.enabled("projectile_effects")) return;
        Vec3d center = position.toCenterPos();
        var bottle = instance.matchProjectile(
                net.minecraft.entity.projectile.thrown.ExperienceBottleEntity.class, center, 1.5);
        if (bottle != null) projectileImpactAt(bottle, vec(center));
    }

    private <T extends ProjectileEntity> T matchProjectile(Class<T> type, Vec3d center, double tolerance) {
        var bounds = new Box(center, center).expand(7);
        T match = null;
        for (var projectile : world.getEntitiesByClass(type, bounds, entity -> !entity.isRemoved())) {
            var position = projectile.getEntityPos();
            var velocity = projectile.getVelocity();
            var offset = center.subtract(position);
            double speedSquared = velocity.lengthSquared();
            // The confirmed server event can arrive before the client advances the final flight ticks.
            double ticks = speedSquared > 1e-6 ? Math.clamp(offset.dotProduct(velocity) / speedSquared, 0, 3) : 0;
            if (position.add(velocity.multiply(ticks)).squaredDistanceTo(center) > tolerance * tolerance) continue;
            if (match != null) return null;
            match = projectile;
        }
        return match;
    }

    public static void localTeleport(PlayerEntity player, Vec3d before, boolean pearlCompatible) {
        if (instance == null || !instance.enabled("teleport_effects")) return;
        if (player.getEntityWorld() == instance.dimensionArrivalWorld) {
            if (instance.dimensionArrivalPosition == null) instance.dimensionArrivalPosition = player.getEntityPos();
            return;
        }
        if (instance.world == null || player.getEntityWorld() != instance.world) return;
        Vec3d after = player.getEntityPos();
        double movement = before.squaredDistanceTo(after);
        if (pearlCompatible && movement > 0.0001) {
            // The position packet may precede the client observing the pearl's final collision.
            instance.relocation = new LocalRelocation(before, after, now());
        } else if (movement >= 64) {
            // Large absolute corrections share this packet with command teleports.
            instance.drawRelocation(player, before, after);
        }
    }

    private void clearDimensionArrival() {
        dimensionArrivalWorld = null;
        dimensionArrivalPosition = null;
    }

    private void updateRelocations(MinecraftClient client) {
        long time = now();
        if (!enabled("teleport_effects")) {
            clearDimensionArrival();
            ownedPearlContacts.clear();
            relocation = null;
            return;
        }
        if (dimensionArrivalWorld != null) {
            if (time > dimensionArrivalDeadline) {
                clearDimensionArrival();
            } else if (world == dimensionArrivalWorld && dimensionArrivalPosition != null &&
                    !(client.currentScreen instanceof net.minecraft.client.gui.screen.world.LevelLoadingScreen)) {
                emit(Type.TELEPORT_ARRIVAL, vec(dimensionArrivalPosition), client.player.getId());
                dimensionArrivals++;
                clearDimensionArrival();
            }
        }
        ownedPearlContacts.removeIf(contact -> time - contact.at() > PEARL_CORRELATION_MS);
        if (relocation == null) return;
        var candidates = ownedPearlContacts.stream()
                .filter(contact -> contact.position().squaredDistanceTo(relocation.after()) <= 9).toList();
        if (candidates.size() == 1) {
            ownedPearlContacts.remove(candidates.getFirst());
            drawRelocation(client.player, relocation.before(), relocation.after());
            pearlRelocations++;
            relocation = null;
        } else if (time - relocation.at() > PEARL_CORRELATION_MS) {
            if (relocation.before().squaredDistanceTo(relocation.after()) >= 64) {
                drawRelocation(client.player, relocation.before(), relocation.after());
            }
            relocation = null;
        }
    }

    private void drawRelocation(PlayerEntity player, Vec3d before, Vec3d after) {
        emit(Type.TELEPORT_DEPARTURE, vec(before), player.getId());
        emit(Type.TELEPORT_ARRIVAL, vec(after), player.getId());
    }

    public static void arrowEntityImpact(int projectileId, int targetId) {
        if (instance == null || instance.world == null || !instance.enabled("projectile_effects")) return;
        var source = instance.world.getEntityById(projectileId);
        var target = instance.world.getEntityById(targetId);
        if (source instanceof ProjectileEntity projectile && kind(projectile) == Kind.ARROW && target != null) {
            projectileImpactAt(projectile, point(target).add(0, target.getHeight() * .55, 0));
        }
    }

    public static void projectileImpact(Entity entity) {
        if (instance == null || !(entity instanceof ProjectileEntity projectile) || entity.getEntityWorld() != instance.world) return;
        projectileImpactAt(projectile, point(projectile));
    }

    private static void projectileImpactAt(ProjectileEntity projectile, Vec3 position) {
        var client = MinecraftClient.getInstance();
        var kind = kind(projectile);
        if (instance.registry.get("projectile_effects") instanceof dev.cinder.visuals.ProjectileEffectsModule module &&
                module.enabled() && client.player != null && position.distanceSq(point(client.player)) <= 96 * 96 &&
                module.accepts(kind, projectile.getOwner() == client.player)) {
            instance.emit(Type.PROJECTILE_IMPACT, position, projectile.getId());
        }
        var teleport = (dev.cinder.visuals.TeleportEffectsModule) instance.registry.get("teleport_effects");
        if (kind == Kind.PEARL && client.player != null && teleport.enabled() && teleport.pearlAccents &&
                (teleport.scope == dev.cinder.visuals.TeleportEffectsModule.Scope.ALL || projectile.getOwner() == client.player)) {
            instance.emit(Type.PEARL_IMPACT, position, projectile.getId());
        }
    }

    public static ItemPhysicsModule itemPhysics(double distanceSquared) {
        if (instance == null) return null;
        var module = (ItemPhysicsModule) instance.registry.get("item_physics");
        return module.enabled() && module.physics && distanceSquared <= module.distance * module.distance ? module : null;
    }

    static int lightmapMode() {
        if (instance == null) return 0;
        var fullbright = (FullbrightModule) instance.registry.get("fullbright");
        var optimizer = (RenderOptimizerModule) instance.registry.get("render_optimizer");
        if (optimizer.fullBright()) return 1;
        if (!fullbright.enabled()) return 0;
        return fullbright.mode == FullbrightModule.Mode.GAMMA ? 1 : 2;
    }

    public static float lightmapNightVision(float vanilla) {
        return lightmapMode() == 2 ? 1f : vanilla;
    }

    public static float lightmapGamma(float vanilla) {
        return lightmapMode() == 1 ? Math.max(8f, vanilla) : vanilla;
    }

    /** Trigger the existing Inspect pose from its configurable Minecraft keybinding. */
    public void triggerInspect() {
        var client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || !enabled("inspect")) return;
        var snapshot = context(client, 1f, false);
        registry.event(new VisualEvent(Type.INSPECT_TRIGGER, null, null, client.player.getId(),
                snapshot.nowMs()), snapshot, renderer);
        ((InspectModule) registry.get("inspect")).begin(client.player.getMainHandStack(), client.player.getOffHandStack());
    }

    public static void applyInspect(Hand hand, net.minecraft.item.ItemStack stack, int side, float equip,
                                    float swing, MatrixStack matrices) {
        if (instance == null || instance.world == null) return;
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world != instance.world) return;
        var inspect = (InspectModule) instance.registry.get("inspect");
        if (client.currentScreen != null || client.player.isUsingItem() || swing > .001f) {
            inspect.clear();
            return;
        }
        inspect.apply(now(), hand == Hand.MAIN_HAND, stack, side, equip, matrices);
    }

    public record FirstPersonPose(float x, float y, float z, float pitch, float yaw, float roll) {}

    /**
     * Evaluate only active cosmetic poses; return null to preserve the vanilla item renderer.
     * This deliberately does not affect server-facing item or player state.
     */
    public static boolean customMainHandSwing() {
        var client = MinecraftClient.getInstance();
        if (instance == null || client.player == null || client.world == null || client.world != instance.world) return false;
        var module = (AnimationsModule) instance.registry.get("animations");
        return module.enabled() && module.style != AnimationsModule.Style.VANILLA && module.hands != AnimationsModule.Hands.OFF_HAND;
    }

    public static AnimationsModule.Swing firstPersonSwing(boolean mainHand, float progress) {
        var client = MinecraftClient.getInstance();
        if (instance == null || client.player == null || client.world == null || client.world != instance.world) return null;
        var module = (AnimationsModule) instance.registry.get("animations");
        if (!module.enabled() || module.style == AnimationsModule.Style.VANILLA ||
                (mainHand && module.hands == AnimationsModule.Hands.OFF_HAND) ||
                (!mainHand && module.hands == AnimationsModule.Hands.MAIN_HAND)) return null;
        return module.advanceSwing(mainHand, progress, System.nanoTime());
    }
    private void sampleCameraMotion(MinecraftClient client) {
        var animations = (AnimationsModule) registry.get("animations");
        if (world == null || world != client.world || client.player == null || !animations.enabled() || !animations.motion) {
            lastCameraSample = 0;
            cameraSwayImpulse = 0;
            return;
        }
        float yaw = client.gameRenderer.getCamera().getYaw();
        long time = System.nanoTime();
        double seconds = (time - lastCameraSample) * 1e-9;
        if (lastCameraSample == 0 || seconds > .25) {
            cameraSwayImpulse = 0;
        } else {
            // changeLookDirection advances both entity yaw fields together. Sample the actual camera each frame.
            float delta = net.minecraft.util.math.MathHelper.wrapDegrees(yaw - lastCameraYaw);
            float impulse = (float) Math.clamp(delta * .035 / Math.max(seconds, .001), -18, 18);
            cameraSwayImpulse += (impulse - cameraSwayImpulse) * (float) -Math.expm1(-seconds * 22);
        }
        lastCameraYaw = yaw;
        lastCameraSample = time;
    }

    public static FirstPersonPose firstPersonPose(Hand hand, float equipProgress, float tickProgress) {
        if (instance == null || instance.world == null) return null;
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world != instance.world) return null;
        float x = 0, y = 0, z = 0, pitch = 0, yaw = 0, roll = 0;
        var animations = (AnimationsModule) instance.registry.get("animations");
        if (animations != null && animations.enabled() &&
                (animations.hands == AnimationsModule.Hands.BOTH ||
                 animations.hands == AnimationsModule.Hands.MAIN_HAND && hand == Hand.MAIN_HAND ||
                 animations.hands == AnimationsModule.Hands.OFF_HAND && hand == Hand.OFF_HAND)) {
            var player = client.player;
            float side = (hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite())
                    == net.minecraft.util.Arm.RIGHT ? 1f : -1f;
            if (animations.motion) {
                float walkAmount = (float) Math.min(1, player.getVelocity().horizontalLength() * 3);
                float landing = instance.landingAt == Long.MIN_VALUE ? 1f
                        : Math.clamp((now() - instance.landingAt) / 260f, 0f, 1f);
                var pose = animations.calculate(System.nanoTime() / 1_000_000_000.0, 0f,
                        (player.age + tickProgress) * .65f, walkAmount, landing);
                x = pose.translateX();
                y = pose.translateY();
                z = pose.translateZ();
                pitch = pose.pitch();
                yaw = instance.cameraSwayImpulse * animations.cameraSway * .24f;
                roll = pose.roll();
            }
            if (animations.smoothSwitch) {
                float progress = Math.clamp(equipProgress, 0f, 1f);
                y -= animations.switchDepth * progress * progress * (3f - 2f * progress);
            }
            if (animations.viewmodel) {
                x += side * .11f;
                y -= .065f;
                z -= .09f;
            }
        }
        if (x == 0 && y == 0 && z == 0 && pitch == 0 && yaw == 0 && roll == 0) return null;
        return new FirstPersonPose(x, y, z, pitch, yaw, roll);
    }

    /** Local sky presentation only; never changes the server's clock. */
    public static long visualTimeOfDay(long vanillaTime) {
        if (instance == null) return vanillaTime;
        var changer = (TimeChangerModule) instance.registry.get("time_changer");
        return changer == null ? vanillaTime : changer.overrideTime(vanillaTime);
    }

    public static boolean optimizerHides(String effect) {
        return instance != null && ((RenderOptimizerModule) instance.registry.get("render_optimizer")).hide(effect);
    }

    public static float lowerFire(float y) {
        return instance == null ? y : ((LowFireModule) instance.registry.get("low_fire")).lower(y);
    }

    public static float fireOpacity(float alpha) {
        return instance == null ? alpha : ((LowFireModule) instance.registry.get("low_fire")).alpha(alpha);
    }

    public static boolean suppressHurtCamera() {
        if (instance == null) return false;
        var optimizer = (RenderOptimizerModule) instance.registry.get("render_optimizer");
        boolean cancel = instance.enabled("no_hurt_cam") || optimizer.hide("hurt_camera");
        if (cancel && MinecraftClient.getInstance().player != null && MinecraftClient.getInstance().player.hurtTime > 0) {
            instance.hurtCameraCancels++;
        }
        return cancel;
    }

    public static int hotbarBobTicks(int vanilla) {
        if (instance == null || !instance.enabled("no_bounce")) return vanilla;
        if (vanilla > 0) instance.suppressedBounces++;
        return 0;
    }

    public static int totemTimer(int vanilla) {
        if (instance == null) return vanilla;
        var module = (TotemAnimationModule) instance.registry.get("totem_animation");
        int ticks = Math.clamp(Math.round(vanilla * module.durationScale()), 1, 400);
        instance.lastTotemDuration = ticks;
        return ticks;
    }

    public int peakLines() { return maxLines; }
    public int peakLabels() { return maxLabels; }
    public int peakFoamEdges() { return maxFoamEdges; }
    public int pearlRelocations() { return pearlRelocations; }
    public int dimensionArrivals() { return dimensionArrivals; }
    public int suppressedBounces() { return suppressedBounces; }
    public int lastTotemDuration() { return lastTotemDuration; }
    public int hurtCameraCancels() { return hurtCameraCancels; }
    public void resetDiagnostics() { maxLines = 0; maxLabels = 0; maxFoamEdges = 0; }
}








