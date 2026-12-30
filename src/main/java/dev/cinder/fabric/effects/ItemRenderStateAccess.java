package dev.cinder.fabric.effects;

public interface ItemRenderStateAccess {
    void cinder$setItemMotion(boolean onGround, float speed, double cameraDistanceSquared);
    boolean cinder$onGround();
    float cinder$speed();
    double cinder$distanceSquared();
}



