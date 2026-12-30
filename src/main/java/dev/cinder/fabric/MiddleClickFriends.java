package dev.cinder.fabric;

import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;

public final class MiddleClickFriends {
    private MiddleClickFriends() {}

    public static Consumer<MinecraftClient> onPress = client -> {};
}
