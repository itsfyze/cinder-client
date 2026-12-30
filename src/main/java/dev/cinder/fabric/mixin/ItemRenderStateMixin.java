package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.ItemRenderStateAccess;

import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
abstract class ItemRenderStateMixin implements ItemRenderStateAccess {
    @Unique private boolean cinder$grounded;
    @Unique private float cinder$horizontalSpeed;
    @Unique private double cinder$cameraDistanceSquared;

    @Override
    public void cinder$setItemMotion(boolean onGround, float speed, double cameraDistanceSquared) {
        cinder$grounded = onGround;
        cinder$horizontalSpeed = speed;
        cinder$cameraDistanceSquared = cameraDistanceSquared;
    }

    @Override public boolean cinder$onGround() { return cinder$grounded; }
    @Override public float cinder$speed() { return cinder$horizontalSpeed; }
    @Override public double cinder$distanceSquared() { return cinder$cameraDistanceSquared; }
}


