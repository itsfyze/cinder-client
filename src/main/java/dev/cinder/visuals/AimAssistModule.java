package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.MathHelper;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.entity.mob.MobEntity;
import java.util.concurrent.ThreadLocalRandom;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Cinder adaptation of Meteor Rejects AimAssist (GPL-3.0).
 * Source: https://github.com/AntiCope/meteor-rejects
 * Source revision: 6a56030ca7481daf9655ca67d3c0750b9fdf1f8b
 * LICENSE and attribution: docs/THIRD_PARTY_NOTICES.md
 * Aiming is available in both integrated and multiplayer worlds, subject to server rules.
 */
public final class AimAssistModule extends VisualModule {
    public enum SortPriority { LowestHealth, HighestHealth, ClosestDistance, ClosestAngle, ClosestToCrosshair, Random }
    public enum AimTarget { Head, Body }
    public enum MobSelection { ALL_MOBS, SELECTED_TYPES }

    /** Comma-separated Minecraft entity IDs, e.g. minecraft:player,minecraft:zombie. */
    public String entities = "minecraft:player";
    public float range = 5.0f;
    public float fov = 360.0f;
    public boolean ignoreWalls = false;
    /** Scoreboard teams often style minigame nametags; don't infer friendship from them alone. */
    public boolean ignoreScoreboardTeams = false;
    public SortPriority priority = SortPriority.LowestHealth;
    public AimTarget aimTarget = AimTarget.Body;
    public boolean instantLook = false;
    public float speed = 5.0f;
    public float strength = 15.0f;
    public boolean requireLeftClick = true;
    public boolean targetPlayers = true;
    public boolean targetMobs = true;
    public MobSelection mobSelection = MobSelection.ALL_MOBS;
    public boolean onlyWhileHoldingWeapon = false;
    public boolean stickyTarget = true;
    public boolean varyAimPoint = false;
    public float aimPointVariation = 0.12f;
    public int aimPointIntervalMs = 450;

    private Entity target;
    private Entity sampledTarget;
    private long lastPointSampleNanos;
    private double pointOffsetX, pointOffsetY, pointOffsetZ;
    private boolean active;
    private long lastFrameNanos;
    private CinderFriends friends = new CinderFriends();
    private String cachedEntityIds;
    private java.util.Set<String> cachedSelection=java.util.Set.of();
    private java.util.Set<String> selection() {
        if(!java.util.Objects.equals(cachedEntityIds,entities)){
            cachedEntityIds=entities;
            cachedSelection=java.util.Set.copyOf(selectedEntityIds(entities));
        }
        return cachedSelection;
    }

    public void setFriends(CinderFriends friends) {
        this.friends = java.util.Objects.requireNonNull(friends);
        target = null;
    }

    @Override public String id() { return "aim_assist"; }

    @Override public void clear() {
        target = null;
        sampledTarget = null;
        lastPointSampleNanos = 0;
        pointOffsetX = pointOffsetY = pointOffsetZ = 0;
        active = false;
        lastFrameNanos = 0;
    }

    public static boolean validEntityIds(String value) {
        if (value == null || value.length() > 128000) return false;
        if (value.isBlank()) return true;
        String[] ids = value.split(",", -1);
        for (String id : ids) {
            String normalized = id.strip().toLowerCase(Locale.ROOT);
            if (normalized.contains("..") || normalized.contains("//")
                    || !normalized.matches("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+")) return false;
        }
        return true;
    }

    public static List<String> selectedEntityIds(String value) {
        if (!validEntityIds(value)) return List.of("minecraft:player");
        if (value.isBlank()) return List.of();
        return Arrays.stream(value.split(","))
                .map(String::strip).map(s -> s.toLowerCase(Locale.ROOT))
                .map(s -> s.contains(":") ? s : "minecraft:" + s)
                .distinct().toList();
    }

    private static float yawTo(PlayerEntity self, Entity other) {
        return (float) Math.toDegrees(Math.atan2(other.getZ() - self.getZ(), other.getX() - self.getX())) - 90.0f;
    }

    /**
     * True angular separation from the center of the view, including pitch.
     * Unlike ClosestAngle's horizontal-only score, this distinguishes players
     * above or below the crosshair as well as players left and right.
     */
    public static double crosshairErrorDegrees(float yaw, float pitch,
                                                double dx, double dy, double dz) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0e-9) return 0.0;
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        double cosPitch = Math.cos(p);
        double dot = (-Math.sin(y) * cosPitch * dx - Math.sin(p) * dy
                + Math.cos(y) * cosPitch * dz) / length;
        return Math.toDegrees(Math.acos(Math.clamp(dot, -1.0, 1.0)));
    }

    private double crosshairError(PlayerEntity self, Entity other) {
        var box = other.getBoundingBox();
        double x = (box.minX + box.maxX) * 0.5;
        double z = (box.minZ + box.maxZ) * 0.5;
        double y = other.getY() + (aimTarget == AimTarget.Head
                ? other.getEyeY() - other.getY()
                : (other.getEyeY() - other.getY()) * 0.5);
        return crosshairErrorDegrees(self.getYaw(), self.getPitch(),
                x - self.getX(), y - self.getEyeY(), z - self.getZ());
    }

    private static boolean ready(MinecraftClient mc) {
        return mc != null && mc.player != null && mc.world != null
                && mc.currentScreen == null && mc.getOverlay()==null && mc.isWindowFocused() && mc.player.isAlive() && !mc.player.isSpectator()
                && (FreecamModule.instance==null || !FreecamModule.instance.active());
    }

    private boolean candidate(MinecraftClient mc, Entity other, java.util.Set<String> selected,
                              boolean checkFov) {
        PlayerEntity self = mc.player;
        if (other == self || other.getEntityWorld() != mc.world || !other.isAlive() || other.isRemoved()) return false;
        if (other instanceof PlayerEntity ? !targetPlayers : !(other instanceof LivingEntity) || !targetMobs) return false;
        boolean selectedType=selected.contains(Registries.ENTITY_TYPE.getId(other.getType()).toString());
        if(!selectedType && !(targetMobs && mobSelection==MobSelection.ALL_MOBS && other instanceof MobEntity))return false;
        if (other.squaredDistanceTo(self) > Math.max(0.0, range) * Math.max(0.0, range)) return false;
        if (!ignoreWalls && !self.canSee(other)) return false;
        if (other instanceof PlayerEntity player) {
            if (player.isSpectator()) return false;
            if (friends.contains(player.getUuid(), player.getGameProfile().name())) return false;
            // Many minigames assign a shared scoreboard team solely for nameplate
            // formatting, even for opponents. Treat a shared team as protected
            // only when its friendly-fire flag actually disallows PvP; allow an
            // explicit user setting for servers with misleading team metadata.
            var team = self.getScoreboardTeam();
            if (!ignoreScoreboardTeams && team != null && team == player.getScoreboardTeam()
                    && !team.isFriendlyFireAllowed()) return false;
        }
        // Once a sticky lock is acquired, moving the crosshair away must not
        // disqualify the original target; range, visibility, friends and team
        // protections still apply to the locked player.
        if (!checkFov) return true;
        double angularError = priority == SortPriority.ClosestToCrosshair
                ? crosshairError(self, other)
                : Math.abs(MathHelper.wrapDegrees(yawTo(self, other) - self.getYaw()));
        return angularError <= Math.clamp(fov, 0.0f, 360.0f) / 2.0f;
    }

    private double score(Entity e, PlayerEntity self) {
        return switch (priority) {
            case LowestHealth -> e instanceof LivingEntity living ? living.getHealth() : Float.MAX_VALUE;
            case HighestHealth -> e instanceof LivingEntity living ? -living.getHealth() : 0;
            case ClosestDistance -> e.squaredDistanceTo(self);
            case ClosestAngle -> Math.abs(MathHelper.wrapDegrees(yawTo(self, e) - self.getYaw()));
            case ClosestToCrosshair -> crosshairError(self, e);
            case Random -> 0;
        };
    }

    public Entity findTarget(MinecraftClient mc) {
        if (!ready(mc)) return null;
        var selected = selection();
        if ((stickyTarget || priority == SortPriority.Random) && target != null
                && candidate(mc, target, selected, !stickyTarget)) return target;
        Entity best = null;
        int seen = 0;
        double min = Double.POSITIVE_INFINITY;
        for (Entity other : mc.world.getEntities()) {
            if (!candidate(mc, other, selected, true)) continue;
            if (priority == SortPriority.Random) {
                if (ThreadLocalRandom.current().nextInt(++seen) == 0) best = other;
                continue;
            }
            double value = score(other, mc.player);
            if (value < min) {
                min = value;
                best = other;
            }
        }
        return best;
    }

    public boolean inputAllowed(MinecraftClient mc) {
        if (!ready(mc)) return false;
        if (requireLeftClick && !mc.options.attackKey.isPressed()) return false;
        var held = mc.player.getMainHandStack();
        return !onlyWhileHoldingWeapon || held.isIn(ItemTags.SWORDS) || held.isIn(ItemTags.AXES)
                || held.isOf(Items.TRIDENT) || held.isOf(Items.MACE);
    }

    public static float rotationFraction(float strength, float speed, boolean instant, double elapsedSeconds) {
        double amount = Math.clamp(strength, 0f, 100f) / 100.0;
        if (amount == 0 || elapsedSeconds <= 0 || (!instant && speed <= 0)) return 0;
        if (instant && amount >= 1) return 1;
        double rate = instant ? 30.0 : Math.max(0, speed) * 4.0;
        return (float) (1.0 - Math.exp(-rate * amount * Math.min(elapsedSeconds, 0.1)));
    }

    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!inputAllowed(mc)) { clear(); return; }
        active = true;
        // First valid target wins for the duration of this held input.
        // Merely passing the crosshair across someone else never transfers a
        // sticky lock. Releasing input calls clear() and permits a fresh lock.
        Entity next = findTarget(mc);
        if (next != target) {
            sampledTarget = null;
            lastPointSampleNanos = 0;
            lastFrameNanos = 0;
            pointOffsetX = pointOffsetY = pointOffsetZ = 0;
        }
        target = next;
    }

    /** Stable within each interval, resampled inside the target's bounding volume. */
    public static double pointOffset(double draw, double extent, float variation) {
        return (Math.clamp(draw, 0.0, 1.0) * 2.0 - 1.0) * Math.max(0.0, extent)
            * Math.clamp(variation, 0.0f, 0.45f);
    }

    private void updateAimPoint(long now) {
        if (!varyAimPoint) {
            sampledTarget = null;
            lastPointSampleNanos = 0;
            pointOffsetX = pointOffsetY = pointOffsetZ = 0;
            return;
        }
        int interval = Math.clamp(aimPointIntervalMs, 100, 2500);
        if (sampledTarget == target && now - lastPointSampleNanos < interval * 1_000_000L) return;
        sampledTarget = target;
        lastPointSampleNanos = now;
        var box = target.getBoundingBox();
        var random = ThreadLocalRandom.current();
        pointOffsetX = pointOffset(random.nextDouble(), (box.maxX - box.minX) * 0.5, aimPointVariation);
        pointOffsetZ = pointOffset(random.nextDouble(), (box.maxZ - box.minZ) * 0.5, aimPointVariation);
        pointOffsetY = pointOffset(random.nextDouble(), (box.maxY - box.minY) * 0.5, aimPointVariation);
    }

    @Override public void frame(VisualContext context, VisualRenderer renderer) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!active || !inputAllowed(mc) || target == null
                || target.isRemoved() || !target.isAlive()) { clear(); return; }
        if (!candidate(mc, target, selection(), !stickyTarget)) { clear(); return; }

        long now = System.nanoTime();
        updateAimPoint(now);
        var box = target.getBoundingBox();
        double centerX = (box.minX + box.maxX) * 0.5;
        double centerZ = (box.minZ + box.maxZ) * 0.5;
        double baselineY = target.getY() + (aimTarget == AimTarget.Head
                ? target.getEyeY() - target.getY() : (target.getEyeY() - target.getY()) * 0.5);
        double heightMargin = (box.maxY - box.minY) * 0.08;
        double aimX = Math.clamp(centerX + pointOffsetX, box.minX, box.maxX);
        double aimY = Math.clamp(baselineY + pointOffsetY, box.minY + heightMargin, box.maxY - heightMargin);
        double aimZ = Math.clamp(centerZ + pointOffsetZ, box.minZ, box.maxZ);
        double dx = aimX - mc.player.getX();
        double dz = aimZ - mc.player.getZ();
        double dy = aimY - mc.player.getEyeY();
        float wantedYaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float wantedPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        double elapsed = lastFrameNanos == 0 ? 1.0 / 60.0 : (now - lastFrameNanos) / 1_000_000_000.0;
        lastFrameNanos = now;
        float fraction = rotationFraction(strength, speed, instantLook, elapsed);
        float yawError = MathHelper.wrapDegrees(wantedYaw - mc.player.getYaw());
        float pitchError = MathHelper.wrapDegrees(wantedPitch - mc.player.getPitch());
        mc.player.setYaw(mc.player.getYaw() + yawError * fraction);
        mc.player.setPitch(Math.clamp(mc.player.getPitch() + pitchError * fraction, -90.0f, 90.0f));
    }
}
