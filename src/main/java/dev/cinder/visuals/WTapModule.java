package dev.cinder.visuals;

public final class WTapModule extends SprintTapModule {
    public WTapModule() {
        chance = 100;
        minDelay = 0;
        maxDelay = 0;
        minHoldTicks = 3;
        maxHoldTicks = 3;
        cooldownMin = 200;
        cooldownMax = 200;
        requireTargetInFront = false;
        minSpeed = 0;
        minSprintTicks = 0;
    }

    @Override public String id() { return "wtap"; }
}
