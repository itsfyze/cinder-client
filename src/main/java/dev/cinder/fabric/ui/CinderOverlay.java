package dev.cinder.fabric.ui;

import net.minecraft.client.MinecraftClient;

/** A Cinder editor draws its own previews. Gameplay HUD callbacks stay registered. */
public interface CinderOverlay {
    static boolean visible(MinecraftClient client) {
        return !client.options.hudHidden && !(client.currentScreen instanceof CinderOverlay);
    }
}
