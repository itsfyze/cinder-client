package dev.cinder.fabric.effects;

/** Counts local input and interaction calls without retaining player or target data. */
public final class AttackInputTracker {
    private static long tick;
    private static long lastRequestTick = Long.MIN_VALUE;
    private static long lastInteractionTick = Long.MIN_VALUE;
    private static long requests;
    private static long interactions;
    private AttackInputTracker() {}
    public static void beginTick() { tick++; }
    public static void resetTick() {
        lastRequestTick = Long.MIN_VALUE;
        lastInteractionTick = Long.MIN_VALUE;
    }
    public static void request() { lastRequestTick = tick; requests++; }
    public static void interaction() { lastInteractionTick = tick; interactions++; }
    public static boolean attackedThisTick() { return lastRequestTick == tick || lastInteractionTick == tick; }
    public static long requests() { return requests; }
    public static long interactions() { return interactions; }
}
