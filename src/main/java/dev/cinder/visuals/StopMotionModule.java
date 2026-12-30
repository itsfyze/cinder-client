package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;

/** One-shot velocity freeze matching the Forge module's enable-then-disable behavior. */
public final class StopMotionModule extends VisualModule {
    public boolean stopX = true, stopY = true, stopZ = true;
    @Override public String id() { return "stop_motion"; }
    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        var velocity = client.player.getVelocity();
        client.player.setVelocity(stopX ? 0 : velocity.x,
                stopY ? 0 : velocity.y, stopZ ? 0 : velocity.z);
        setEnabled(false);
    }
}
