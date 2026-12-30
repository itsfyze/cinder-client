package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;

public final class FlyModule extends VisualModule {
    public enum Mode { Abilities, LegacyGranted, Velocity }
    public Mode mode = Mode.Abilities;
    public float flySpeed = 0.1F;
    public float horizontalSpeed = 1f;
    public float verticalSpeed = 1f;
    public float sprintMultiplier = 1.5f;
    public boolean smoothMovement = true;
    public float smoothingStrength = 0.5f;
    public boolean autoDisableOnWorldChange = true;
    public boolean velocityNoSneak = false;

    private ClientWorld previousWorld;
    private float horizontalFactor = 1f;
    private float verticalFactor = 1f;

    @Override public String id() { return "fly"; }

    public void update(MinecraftClient client) {
        if (previousWorld != client.world) {
            if (previousWorld != null && autoDisableOnWorldChange) setEnabled(false);
            previousWorld = client.world;
            clear();
        }
        var player = client.player;
        if (!allowed(client, player)) {
            clear();
            return;
        }
        boolean sprint = client.options.sprintKey.isPressed();
        float factor = sprint ? sprintMultiplier : 1f;
        float step = smoothMovement ? MathHelper.lerp(smoothingStrength, 1f, 0.15f) : 1f;
        horizontalFactor = MathHelper.lerp(step, horizontalFactor, horizontalSpeed * factor);
        verticalFactor = MathHelper.lerp(step, verticalFactor, verticalSpeed * factor);
    }

    private boolean allowed(MinecraftClient client, ClientPlayerEntity player) {
        return enabled() && mode == Mode.LegacyGranted && player != null && client.world != null && player.isAlive()
                && !player.isSpectator() && !player.hasVehicle()
                && player.getAbilities().allowFlying && player.getAbilities().flying
                && client.getOverlay() == null && client.isWindowFocused();
    }

    public float horizontal(float vanilla, ClientPlayerEntity player) {
        if (!allowed(MinecraftClient.getInstance(), player)) return vanilla;
        return player.getAbilities().getFlySpeed() * horizontalFactor;
    }

    public float vertical(float vanilla, ClientPlayerEntity player) {
        return allowed(MinecraftClient.getInstance(), player) ? vanilla * verticalFactor : vanilla;
    }

    @Override public void clear() {
        horizontalFactor = 1f;
        verticalFactor = 1f;
    }
}
