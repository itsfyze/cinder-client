package dev.cinder.basefinding.setting;

import dev.cinder.basefinding.render.Color;

public final class ProfileColor extends ColorSetting {
    public ProfileColor(String name, String description, int argb) {
        super(name, description, Color.fromPacked(argb));
    }

    public Color read(int rgb, int alpha) {
        set(Color.fromPacked((alpha & 255) << 24 | (rgb & 0xFFFFFF)));
        return get();
    }
}
