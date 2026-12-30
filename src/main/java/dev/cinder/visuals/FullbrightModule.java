package dev.cinder.visuals;

public final class FullbrightModule extends VisualModule {
    public enum Mode { GAMMA, NIGHTVISION }
    public Mode mode = Mode.GAMMA;

    @Override
    public String id() {
        return "fullbright";
    }
}

