package dev.cinder.visuals;

/**
 * Cinder 1.8.9 Particle Multiplier port. Preserves the original per-world-tick
 * budget so an attack particle burst cannot flood the game's particle engine.
 * Vanilla particle spawning is never cancelled.
 */
public final class ParticleMultiplierModule extends VisualModule {
    public int multiplier = 2;
    public boolean critical = true;
    public boolean enchanted = true;

    private long lastTick = Long.MIN_VALUE;
    private Object lastWorld;
    private int remaining;
    private int totalExtraRequests;

    /** Exposed for isolated in-game diagnostics; not a user setting. */
    public int totalExtraRequests() { return totalExtraRequests; }

    @Override public String id() { return "particle_multiplier"; }

    @Override public void clear() {
        lastWorld = null;
        lastTick = Long.MIN_VALUE;
        remaining = 0;
    }

    /**
     * Returns additional copies for a supported vanilla particle. Each natural
     * particle always remains present. Caller must pass its current world token.
     */
    public int extras(boolean isCrit, boolean isEnchanted, long tick, Object currentWorld) {
        if (!enabled() || currentWorld == null ||
                !((isCrit && critical) || (isEnchanted && enchanted))) return 0;
        if (lastWorld != currentWorld || lastTick != tick) {
            lastWorld = currentWorld;
            lastTick = tick;
            remaining = 32;
        }
        int count = Math.min(remaining, Math.clamp(multiplier, 1, 5) - 1);
        remaining -= count;
        totalExtraRequests += count;
        return count;
    }
}
