package dev.cinder.fabric.mixin;

import dev.cinder.fabric.menu.CinderMenuArt;
import dev.cinder.fabric.menu.CinderTransit;
import dev.cinder.fabric.ui.CinderUiTokens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PressableWidget.class)
abstract class CinderConnectCancelButtonMixin {
    @Unique private long cinder$last;
    @Unique private float cinder$heat;
    @Unique private Text cinder$previous;
    @Unique private Text cinder$label;

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void cinder$transitAction(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        var mc = MinecraftClient.getInstance();
        var screen = mc.currentScreen;
        if (screen == null || !CinderTransit.ownsBackground(screen)
                || !((Object) this instanceof ButtonWidget b) || !screen.children().contains(b)) return;
        boolean hot = b.active && (b.isHovered() || b.isFocused());
        boolean down = hot && b.isHovered() && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        long now = System.nanoTime();
        cinder$heat = CinderUiTokens.approach(cinder$heat, hot, (now - cinder$last) * 1.e-9f);
        cinder$last = now;
        CinderMenuArt.action(ctx, b.getX(), b.getY(), b.getWidth(), b.getHeight(), cinder$heat, down, b.active);
        if (cinder$previous != b.getMessage()) {
            cinder$previous = b.getMessage();
            cinder$label = CinderMenuArt.label(cinder$previous);
        }
        float u = CinderMenuArt.unit(screen.width, screen.height);
        CinderMenuArt.text(ctx, mc.textRenderer, cinder$label, b.getX() + b.getWidth() / 2,
                b.getY() + b.getHeight() / 2 + (down ? 1 : 0), b.getWidth() - 14,
                b.active ? CinderMenuArt.PAPER : 0xFFAA96B4, Math.max(.9f, u), true);
        ci.cancel();
    }
}
