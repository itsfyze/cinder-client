package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;

/**
 * Direct camera/animation port of SoberClient FreeLook.
 * Cinder compatibility: public fields are persisted by ModuleSettings; activation is driven by
 * the existing independently persisted __freelook key binding.
 */
public final class FreelookModule extends VisualModule {
    public enum ActivationMode { Hold, Toggle }

    public static FreelookModule instance;
    public static KeyBinding holdKey;

    // Original SoberClient settings and defaults.
    public int distance = 4;
    public boolean ignoreWalls = true; // Original "Through Walls".
    public int smoothness = 6;
    public boolean animation = true;

    // Cinder activation extension.
    public ActivationMode activationMode = ActivationMode.Hold;
    private ActivationMode lastActivationMode = ActivationMode.Hold;

    private boolean active;
    private boolean toggled;
    private Perspective previous;
    private float yaw;
    private float pitch;
    private double shownDistance;
    private long lastFrame;
    private long enterAt;
    private double enterFrom;
    private boolean exiting;
    private long exitAt;
    private float exitYaw;
    private float exitPitch;
    private double exitFrom;
    private ClientPlayerEntity owner;
    private ClientWorld ownerWorld;

    private static final double ENTER = 0.28;
    private static final double EXIT = 0.22;
    private static final double HEAD = 0.7;
    private static final double VANILLA_DISTANCE = 4.0;

    public FreelookModule() {
        instance = this;
        setEnabled(true);
    }

    @Override public String id() { return "freelook"; }

    @Override
    public void tick(VisualContext context, VisualRenderer renderer) {
        refresh();
    }

    /**
     * Resolve the configured activation mode and keep the original perspective lifecycle.
     * Called from the client tick and the existing mouse/camera hooks.
     */
    public boolean refresh() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (lastActivationMode != activationMode) {
            // A profile or GUI mode change must not carry a previous toggle into the new mode.
            lastActivationMode = activationMode;
            clear();
        }
        if (!enabled()) {
            if (active || exiting || previous != null) clear();
            return false;
        }
        if (owner != null && (owner != mc.player || ownerWorld != mc.world)) {
            clear();
            discardQueuedActivation();
            return false;
        }
        if (mc.player == null || mc.world == null) {
            clear();
            discardQueuedActivation();
            return false;
        }
        if (mc.currentScreen != null || mc.getOverlay() != null || mc.getCameraEntity() != mc.player) {
            if (active) stop();
            return false;
        }
        FreecamModule freecam = FreecamModule.instance;
        if (freecam != null && freecam.active()) {
            clear();
            return false;
        }

        boolean wants;
        if (activationMode == ActivationMode.Hold) {
            discardQueuedActivation();
            wants = holdKey != null && holdKey.isPressed();
        } else {
            if (holdKey != null) while (holdKey.wasPressed()) toggled = !toggled;
            wants = toggled;
        }

        if (wants) {
            if (!active) start();
        } else if (active) {
            stop();
        }
        return active;
    }

    private void discardQueuedActivation() {
        if (holdKey != null) while (holdKey.wasPressed()) { /* discard presses from the previous mode/context */ }
    }

    private void start() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;

        if (exiting) {
            exiting = false;
            enterFrom = shownDistance;
        } else {
            yaw = mc.player.getYaw();
            pitch = mc.player.getPitch();
            previous = mc.options.getPerspective();
            enterFrom = previous == Perspective.FIRST_PERSON ? 0.0 : VANILLA_DISTANCE;
        }

        owner = mc.player;
        ownerWorld = mc.world;
        enterAt = System.nanoTime();
        lastFrame = 0L;
        if (!animation) {
            shownDistance = distance;
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        } else {
            shownDistance = enterFrom;
            if (enterFrom >= HEAD) mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
        active = true;
    }

    /** Original release animation; camera restoration is immediate if its owner is gone. */
    private void stop() {
        if (!active) return;
        active = false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (animation && mc.player != null && mc.world != null && owner == mc.player
                && ownerWorld == mc.world && previous != null) {
            exiting = true;
            exitAt = System.nanoTime();
            exitYaw = yaw;
            exitPitch = pitch;
            exitFrom = shownDistance;
        } else {
            finishExit();
        }
    }

    private void finishExit() {
        exiting = false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (previous != null) mc.options.setPerspective(previous);
        previous = null;
        owner = null;
        ownerWorld = null;
        lastFrame = 0L;
        shownDistance = 0.0;
    }

    /** Immediate lifecycle cleanup for module disable, world swap, disconnect or respawn. */
    @Override
    public void clear() {
        toggled = false;
        active = false;
        if (previous != null) finishExit();
        else {
            exiting = false;
            owner = null;
            ownerWorld = null;
            lastFrame = 0L;
            shownDistance = 0.0;
        }
        discardQueuedActivation();
    }

    public boolean exiting() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (exiting && (mc.player == null || mc.world == null
                || owner != mc.player || ownerWorld != mc.world)) finishExit();
        return exiting;
    }

    public void move(double dx, double dy) {
        if (!active()) return;
        yaw += (float) dx * 0.15F;
        pitch = MathHelper.clamp(pitch + (float) dy * 0.15F, -90.0F, 90.0F);
    }

    public boolean scroll(double amount) {
        if (!active() || amount == 0.0) return false;
        distance = Math.clamp(distance - (int) Math.signum(amount), 1, 50);
        return true;
    }

    private static double easeOut(double t) {
        double f = 1.0 - Math.max(0.0, Math.min(1.0, t));
        return 1.0 - f * f * f;
    }

    private static double easeInOut(double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        return t < 0.5 ? 4.0 * t * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 3.0) / 2.0;
    }

    private double exitProgress() {
        return easeInOut((System.nanoTime() - exitAt) / 1.0E9 / EXIT);
    }

    /** Original donor distance interpolation, zoom smoothing and enter/exit animation. */
    public double distance() {
        long now = System.nanoTime();
        double dt = lastFrame == 0L ? 0.0 : Math.min(0.1, (now - lastFrame) / 1.0E9);
        lastFrame = now;
        if (exiting) {
            if (!exiting()) return 0.0;
            double progress = exitProgress();
            double end = previous == Perspective.FIRST_PERSON ? 0.0 : VANILLA_DISTANCE;
            shownDistance = MathHelper.lerp(progress, exitFrom, end);
            if (previous == Perspective.FIRST_PERSON && shownDistance < HEAD) {
                MinecraftClient.getInstance().options.setPerspective(Perspective.FIRST_PERSON);
            }
            if (progress >= 1.0) finishExit();
            return shownDistance;
        }

        if (!active()) return 0.0;
        double target = Math.clamp(distance, 1, 50);
        double age = (now - enterAt) / 1.0E9;
        if (animation && age < ENTER) {
            shownDistance = MathHelper.lerp(easeOut(age / ENTER), enterFrom, target);
        } else if (smoothness == 0) {
            shownDistance = target;
        } else {
            shownDistance += (target - shownDistance)
                    * (1.0 - Math.exp(-dt * (22.0 - Math.clamp(smoothness, 0, 10) * 2.0)));
        }
        if (shownDistance >= HEAD
                && MinecraftClient.getInstance().options.getPerspective() == Perspective.FIRST_PERSON) {
            MinecraftClient.getInstance().options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
        return shownDistance;
    }

    public boolean ignoreWalls() { return ignoreWalls; }

    public float yaw() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return exiting && mc.player != null
                ? MathHelper.lerpAngleDegrees((float) exitProgress(), exitYaw, mc.player.getYaw())
                : yaw;
    }

    public float pitch() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return exiting && mc.player != null
                ? MathHelper.lerp((float) exitProgress(), exitPitch, mc.player.getPitch())
                : pitch;
    }

    public boolean active() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return enabled() && active && owner != null && owner == mc.player && ownerWorld == mc.world;
    }

    public float hint() {
        if (!exiting && active()) {
            double age = (System.nanoTime() - enterAt) / 1.0E9;
            return age < 0.2 ? (float) easeOut(age / 0.2) : 1.0F;
        }
        return 0.0F;
    }

    public String getInfoString() { return distance + "m"; }
}