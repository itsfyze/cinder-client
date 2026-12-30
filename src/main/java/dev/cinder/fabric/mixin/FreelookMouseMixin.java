package dev.cinder.fabric.mixin;

import dev.cinder.visuals.FreecamModule;
import dev.cinder.visuals.FreelookModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
abstract class FreelookMouseMixin {
    @Redirect(method="updateMouse", at=@At(value="INVOKE",
            target="Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"))
    private void cinder$look(ClientPlayerEntity player, double x, double y) {
        var freecam = FreecamModule.instance;
        if (freecam != null && freecam.active()) {
            freecam.turn(x, y);
            return;
        }
        var mod = FreelookModule.instance;
        if (mod != null && mod.refresh()) mod.move(x, y);
        else player.changeLookDirection(x, y);
    }

    @Inject(method="onMouseScroll", at=@At("HEAD"), cancellable=true, require=0)
    private void cinder$freecamScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        var freecam = FreecamModule.instance;
        var client = MinecraftClient.getInstance();
        if (window != client.getWindow().getHandle() || client.currentScreen != null || client.player == null || vertical == 0.0) return;
        if (freecam != null && freecam.adjustSpeed(vertical)) {
            ci.cancel();
            return;
        }
        var freelook = FreelookModule.instance;
        if (freelook != null && freelook.refresh() && freelook.scroll(vertical)) ci.cancel();
    }
}
