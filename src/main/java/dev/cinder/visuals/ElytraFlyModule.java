package dev.cinder.visuals;

public final class ElytraFlyModule extends VisualModule {
    public enum Mode { Vanilla, Pitch40, Bounce }
    public enum YawLock { Smart, Simple, None }
    public enum ChestSwap { Always, Never, WaitForGround }

    public Mode mode = Mode.Vanilla;
    public boolean autoTakeOff = false;
    public float fallMultiplier = 0.01f;
    public float horizontalSpeed = 1;
    public float verticalSpeed = 1;
    public boolean acceleration = false;
    public float accelerationStep = 1;
    public float accelerationStart = 0;
    public boolean stopInWater = true;
    public boolean noUnloadedChunks = true;
    public boolean autoHover = false;
    public boolean noCrash = false;
    public int crashLookAhead = 5;
    public int pitch40LowerBounds = 180;
    public int pitch40UpperBounds = 220;
    public float pitch40RotateSpeedUp = 5.45f;
    public float pitch40RotateSpeedDown = 0.9f;
    public boolean autoJump = true;
    public YawLock yawLock = YawLock.Smart;
    public float yaw = 0;
    public boolean pitchLock = true;
    public float pitch = 85;
    public boolean restart = true;
    public int restartDelay = 7;
    public boolean sprintConstantly = true;
    public boolean manualTakeoff = false;
    public boolean elytraReplace = false;
    public int replaceDurability = 2;
    public ChestSwap chestSwap = ChestSwap.Never;
    public boolean replenishFireworks = false;
    public int replenishSlot = 9;
    public boolean autoPilot = false;
    public boolean useFireworks = false;
    public float fireworkDelay = 8;
    public int minimumHeight = 120;

    @Override public String id() { return "elytra_fly"; }

    public Rules rules() {
        return new Rules(mode, autoTakeOff, fallMultiplier, horizontalSpeed, verticalSpeed, acceleration,
                accelerationStep, accelerationStart, stopInWater, noUnloadedChunks, autoHover, noCrash, crashLookAhead,
                pitch40LowerBounds, pitch40UpperBounds, pitch40RotateSpeedUp, pitch40RotateSpeedDown, autoJump, yawLock,
                yaw, pitchLock, pitch, restart, restartDelay, sprintConstantly, manualTakeoff, elytraReplace,
                replaceDurability, chestSwap, replenishFireworks, replenishSlot, autoPilot, useFireworks, fireworkDelay,
                minimumHeight);
    }

    public record Rules(Mode mode, boolean autoTakeOff, float fallMultiplier, float horizontalSpeed,
                        float verticalSpeed, boolean acceleration, float accelerationStep, float accelerationStart,
                        boolean stopInWater, boolean noUnloadedChunks, boolean autoHover, boolean noCrash,
                        int crashLookAhead, int lowerBound, int upperBound, float rotateUp, float rotateDown,
                        boolean autoJump, YawLock yawLock, float yaw, boolean pitchLock, float pitch,
                        boolean restart, int restartDelay, boolean sprintConstantly, boolean manualTakeoff,
                        boolean replace, int replaceDurability, ChestSwap chestSwap, boolean replenish,
                        int replenishSlot, boolean autoPilot, boolean useFireworks, float fireworkDelay,
                        int minimumHeight) {}
}
