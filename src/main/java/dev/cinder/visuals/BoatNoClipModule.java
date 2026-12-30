package dev.cinder.visuals;

public final class BoatNoClipModule extends VisualModule {
    public float speed = 10;
    public float speedInsideBlocks = 5;
    public float verticalSpeed = 6;
    public float fallSpeed = 0;

    @Override public String id() { return "boat_no_clip"; }
}
