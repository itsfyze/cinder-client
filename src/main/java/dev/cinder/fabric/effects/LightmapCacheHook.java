package dev.cinder.fabric.effects;

import java.util.function.BooleanSupplier;

public final class LightmapCacheHook implements BooleanSupplier {
    private int previousMode;

    @Override
    public boolean getAsBoolean() {
        int mode = FabricVisualRuntime.lightmapMode();
        boolean changed = mode != previousMode;
        previousMode = mode;
        return changed;
    }
}

