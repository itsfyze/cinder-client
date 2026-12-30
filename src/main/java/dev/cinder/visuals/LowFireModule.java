package dev.cinder.visuals;

public final class LowFireModule extends VisualModule {
    public enum Height { VANILLA, LOW, VERY_LOW, CUSTOM }
    public Height heightPreset = Height.LOW;
    public int customLowering = 25;
    public int opacity = 100;

    @Override
    public String id() {
        return "low_fire";
    }

    public float lower(float y) {
        if (!enabled()) return y;
        float offset = switch (heightPreset) {
            case VANILLA -> 0;
            case LOW -> 0.25f;
            case VERY_LOW -> 0.45f;
            case CUSTOM -> Math.clamp(customLowering, 0, 60) / 100f;
        };
        return y - offset;
    }

    public float alpha(float vanilla) {
        return enabled() ? vanilla * (Math.clamp(opacity, 0, 100) / 100f) : vanilla;
    }
}

