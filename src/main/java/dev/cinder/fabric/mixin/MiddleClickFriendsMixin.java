package dev.cinder.fabric.mixin;

import dev.cinder.fabric.MiddleClickFriends;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
abstract class MiddleClickFriendsMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void cinder$friendClick(long window, MouseInput input, int action, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (window == client.getWindow().getHandle() && client.isWindowFocused() &&
            input.button() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && action == GLFW.GLFW_PRESS) {
            MiddleClickFriends.onPress.accept(client);
        }
    }
}
