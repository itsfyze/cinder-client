package dev.cinder.visuals;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

public final class SpiderModule extends VisualModule {
    private static final double CLIMB_VELOCITY_THRESHOLD = 0.2;
    public float climbSpeed = 0.2f;

    @Override public String id() { return "spider"; }

    public static void climb(PlayerEntity player, boolean touchingWall, float climbSpeed) {
        if (!player.isAlive() || player.isSpectator() || player.hasVehicle() || !touchingWall) return;

        Vec3d velocity = player.getVelocity();
        if (velocity.y < CLIMB_VELOCITY_THRESHOLD) {
            player.setVelocity(velocity.x, climbSpeed, velocity.z);
        }
    }
}
