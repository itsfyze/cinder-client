package dev.cinder.visuals;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.lwjgl.glfw.GLFW;

/**
 * Shares attack eligibility and pulse timing across the two movement modules.
 */
public abstract class SprintTapModule extends VisualModule {
    public enum Mode { Legit, Input }
    private enum State { IDLE, WAITING, TAPPING }

    public Mode mode = Mode.Legit;
    public int chance = 35;
    public int minDelay = 150;
    public int maxDelay = 300;
    public int minHoldTicks = 2;
    public int maxHoldTicks = 4;
    public int cooldownMin = 400;
    public int cooldownMax = 900;
    public double maxRange = 3.0;
    public boolean onlyGround;
    public boolean onlySprint = true;
    public boolean requireTargetInFront = true;
    public double targetConeDeg = 100;
    public double minSpeed = 0.08;
    public int minSprintTicks = 4;

    private State state = State.IDLE;
    private ClientWorld world;
    private ClientPlayerEntity player;
    private Mode tapMode;
    private long phaseEndNanos;
    private int holdTicksRemaining;
    private long suppressUntilNanos;
    private int sprintTicks;

    // A candidate's tick belongs to a specific player instance. Clearing it on
    // every restore() permits a second chance roll later in that same tick.
    // Tracking identity fixes respawns without sacrificing the duplicate guard.
    private PlayerEntity lastCandidatePlayer;
    private ClientWorld lastCandidateWorld;
    private int lastCandidateTick = -1;

    public final boolean busy() { return enabled() && state != State.IDLE; }

    /** Registered once through FabricVisualRuntime's static client-tick hook. */
    public void onTick(MinecraftClient client) {
        if (!enabled()) {
            sprintTicks = 0;
            if (state != State.IDLE) restore();
            return;
        }
        boolean sprinting = client.player != null && client.player.isSprinting();
        sprintTicks = sprinting ? Math.min(100000, sprintTicks + 1) : 0;
        if (state == State.IDLE) return;

        if (!ready(client) || player != client.player || world != client.world) {
            restore();
            return;
        }
        if (mode != tapMode) {
            restore();
            return;
        }
        if (!physicalForward(client) || physicalBack(client)) {
            restore();
            return;
        }

        long now = System.nanoTime();
        if (state == State.WAITING) {
            if (now - phaseEndNanos >= 0) {
                state = State.TAPPING;
            }
        } else if (state == State.TAPPING && --holdTicksRemaining <= 0) {
            suppressUntilNanos = now + millis(sample(ThreadLocalRandom.current(), cooldownMin, cooldownMax));
            restore();
        }
    }

    /**
     * Read-only query immediately before KeyboardInput snapshots movement.
     * This second physical-input gate prevents a released W key from causing
     * synthesized backward movement between the tick event and the snapshot.
     */
    public Mode movementMode(MinecraftClient client) {
        if (state != State.TAPPING) return null;
        if (!enabled() || !ready(client) || player != client.player || world != client.world
                || mode != tapMode) {
            restore();
            return null;
        }
        boolean forward = physicalForward(client);
        boolean back = physicalBack(client);
        if (!forward || back) {
            restore();
            return null;
        }
        return tapMode;
    }

    public void onAttack(MinecraftClient client, PlayerEntity attacker, Entity target) {
        if (!enabled() || attacker != client.player || !ready(client)
                || !(target instanceof LivingEntity living) || !living.isAlive()
                || target == attacker || target.getEntityWorld() != client.world
                || (onlySprint && !attacker.isSprinting())
                || (onlySprint && sprintTicks < minSprintTicks)
                || (requireTargetInFront && !inFrontCone(attacker, target, targetConeDeg))
                || horizontalSpeed(attacker) < minSpeed || !controlsAllowTap(client)) return;

        double reach = Math.min(maxRange, Math.min(attacker.getEntityInteractionRange(), 6.0));
        if (target.getBoundingBox().squaredMagnitude(attacker.getEyePos()) > reach * reach) return;

        if (lastCandidatePlayer != attacker || lastCandidateWorld != client.world) {
            lastCandidatePlayer = attacker;
            lastCandidateWorld = client.world;
            lastCandidateTick = -1;
        }
        if (lastCandidateTick == attacker.age) return;
        lastCandidateTick = attacker.age; // before chance roll: no same-tick rerolls

        if (state != State.IDLE) return;

        long now = System.nanoTime();
        if (now - suppressUntilNanos < 0) return;

        var random = ThreadLocalRandom.current();
        if (chance <= 0 || (chance < 100 && random.nextInt(100) >= chance)) return;

        phaseEndNanos = now + millis(sample(random, minDelay, maxDelay));
        holdTicksRemaining = sampleTicks(random, minHoldTicks, maxHoldTicks);
        player = client.player;
        world = client.world;
        tapMode = mode;
        state = State.WAITING;
    }

    private boolean controlsAllowTap(MinecraftClient client) {
        return (!onlyGround || client.player.isOnGround())
                && physicalForward(client) && !physicalBack(client);
    }

    private static boolean ready(MinecraftClient client) {
        return client != null && client.world != null && client.player != null && client.player.isAlive()
                && !client.player.isSpectator() && client.currentScreen == null
                && client.getOverlay() == null && client.isWindowFocused() && !client.isPaused();
    }

    private static boolean physicalForward(MinecraftClient client) {
        KeyBinding binding = client.options.forwardKey;
        var key = KeyBindingHelper.getBoundKeyOf(binding);
        return switch (key.getCategory()) {
            case KEYSYM -> key.getCode() >= 0 && InputUtil.isKeyPressed(client.getWindow(), key.getCode());
            case MOUSE -> key.getCode() >= 0 && GLFW.glfwGetMouseButton(
                    client.getWindow().getHandle(), key.getCode()) == GLFW.GLFW_PRESS;
            case SCANCODE -> binding.isPressed(); // best-effort fallback
        };
    }

    private static boolean physicalBack(MinecraftClient client) {
        KeyBinding binding = client.options.backKey;
        var key = KeyBindingHelper.getBoundKeyOf(binding);
        return switch (key.getCategory()) {
            case KEYSYM -> key.getCode() >= 0 && InputUtil.isKeyPressed(client.getWindow(), key.getCode());
            case MOUSE -> key.getCode() >= 0 && GLFW.glfwGetMouseButton(
                    client.getWindow().getHandle(), key.getCode()) == GLFW.GLFW_PRESS;
            case SCANCODE -> binding.isPressed(); // best-effort fallback
        };
    }

    private static boolean inFrontCone(PlayerEntity attacker, Entity target, double coneDeg) {
        double dx = target.getX() - attacker.getX();
        double dz = target.getZ() - attacker.getZ();
        double len = Math.hypot(dx, dz);
        if (len < 1.0E-4) return true;
        float yawRad = attacker.getYaw() * ((float) Math.PI / 180f);
        double dot = (-Math.sin(yawRad) * dx + Math.cos(yawRad) * dz) / len;
        return dot >= Math.cos(Math.toRadians(coneDeg / 2.0));
    }

    private static double horizontalSpeed(PlayerEntity player) {
        var v = player.getVelocity();
        return Math.hypot(v.x, v.z);
    }

    private static int sample(ThreadLocalRandom random, int min, int max) {
        int lo = Math.max(0, min);
        int hi = Math.max(lo, max);
        return lo >= hi ? hi : random.nextInt(lo, hi + 1);
    }

    private static int sampleTicks(ThreadLocalRandom random, int min, int max) {
        return Math.max(1, sample(random, Math.max(1, min), Math.max(1, max)));
    }

    private static long millis(int value) { return value * 1_000_000L; }

    /** Emergency cancellation preserves cooldown and same-tick candidate identity. */
    public void restore() {
        state = State.IDLE;
        player = null;
        world = null;
        tapMode = null;
    }

    /** Complete reset on disable/profile/world reset, including deduplication state. */
    @Override public void clear() {
        restore();
        suppressUntilNanos = 0L;
        sprintTicks = 0;
        lastCandidateTick = -1;
        lastCandidatePlayer = null;
        lastCandidateWorld = null;
    }
}
