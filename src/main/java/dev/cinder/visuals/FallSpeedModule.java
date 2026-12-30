package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;

/** Modern adaptation of the Forge FallSpeed module. */
public final class FallSpeedModule extends VisualModule {
    public double motion = 5.0;
    public boolean disableXZMotion = true;
    @Override public String id() { return "fall_speed"; }
    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        var client = MinecraftClient.getInstance();
        var player = client.player;
        if (player == null || client.world == null || client.currentScreen != null ||
            player.isCreative() || player.isSpectator() || player.getAbilities().flying ||
            player.hasVehicle() || player.isClimbing() || player.isTouchingWater() || player.isInLava() ||
            player.isGliding() || player.fallDistance < 2.5 || player.getVelocity().y >= 0) return;
        var velocity = player.getVelocity();
        double speed = Double.isFinite(motion) ? Math.max(0.0, Math.min(8.0, motion)) : 5.0;
        player.setVelocity(disableXZMotion ? 0 : velocity.x, -speed, disableXZMotion ? 0 : velocity.z);
    }
}
