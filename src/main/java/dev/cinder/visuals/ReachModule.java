package dev.cinder.visuals;

import net.minecraft.entity.player.PlayerEntity;

public final class ReachModule extends VisualModule {
    public enum Mode { Extra, LegacyCap }
    public Mode mode = Mode.Extra;
    public int entityExtra = 5;
    public int blockExtra = 5;
    public float entityInteractionDistance = 3f;
    public float blockInteractionDistance = 4.5f;
    public boolean displayConfiguredDistance = true;

    @Override public String id() { return "reach"; }

    public double limit(PlayerEntity player, double granted, boolean block) {
        if (!enabled() || player.isSpectator() || mode == Mode.Extra) return granted;
        return Math.min(granted, block ? blockInteractionDistance : entityInteractionDistance);
    }
}
