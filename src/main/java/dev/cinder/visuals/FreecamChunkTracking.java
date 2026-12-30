package dev.cinder.visuals;

public interface FreecamChunkTracking {
    boolean cinder$follow(int cameraX, int cameraZ, int distance);
    boolean cinder$restoreTracking();
    boolean cinder$applyDonorTracking(int x, int z, int distance);
}
