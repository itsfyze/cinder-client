package dev.cinder.visuals;

public final class SafeWalkModule extends VisualModule {
    /** Ordinary ledge clipping is on by default; bridging restrictions are opt-in. */
    public boolean blocksOnly = false, lookDown = false, backwardOnly = false;
    public int minimumPitch = 70, maximumPitch = 85;
    /** Visibly crouch when trying to move beyond supported ground. */
    public boolean autoSneak = true;
    @Override public String id() { return "safe_walk"; }
    @Override public void clear() { SneakInputCoordinator.release(this); }
}
