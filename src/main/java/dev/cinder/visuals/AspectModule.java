package dev.cinder.visuals;

public final class AspectModule extends VisualModule {
    private static volatile float activeRatio = 0.0f;
    public float ratio = 1.6f;

    @Override
    public String id() { return "aspect"; }

    @Override
    public void onEnabled() { update(); }

    @Override
    public void clear() { activeRatio = 0.0f; }

    @Override
    public void tick(VisualContext context, VisualRenderer renderer) { update(); }

    private void update() {
        activeRatio = enabled() ? clamp(ratio, 0.5f, 8.0f) : 0.0f;
    }

    public static float aspect(float original) {
        float value = activeRatio;
        return value > 0.0f ? value : original;
    }
}
