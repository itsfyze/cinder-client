package dev.cinder.visuals;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.MinecraftClient;

/** Forge Sprint: hold sprint for forward movement, optionally for every direction. */
public final class SprintModule extends VisualModule {
    public boolean allDirections = false;
    public boolean ignoreBlindness = false;
    @Override public String id() { return "sprint"; }
    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        var client = MinecraftClient.getInstance();
        var player = client.player;
        if (player == null || client.currentScreen != null || player.isSpectator()) return;
        if (!ignoreBlindness && player.hasBlindnessEffect()) return;
        var forwardTap = FabricVisualRuntime.forwardTap();
        // WTap restores the key before this end-of-tick callback. Respect the snapshot.
        if (forwardTap != null && forwardTap.movementMode(client) != null
                && !player.input.playerInput.forward()) return;
        boolean cameraOwnsKeys = FreecamModule.instance != null && FreecamModule.instance.ownsKeys();
        if (cameraOwnsKeys) return; // Freecam owns the preserved sprint request.
        boolean forwards = client.options.forwardKey.isPressed();
        boolean sideways = client.options.leftKey.isPressed() || client.options.rightKey.isPressed() || client.options.backKey.isPressed();
        if ((forwards || (allDirections && sideways)) && !client.options.sneakKey.isPressed()) {
            player.setSprinting(true);
        }
    }
}
