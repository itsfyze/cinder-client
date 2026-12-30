package dev.cinder.fabric.mixin;

import dev.cinder.fabric.window.CinderWindowIcon;
import net.minecraft.client.util.Icons;
import net.minecraft.client.util.Window;
import net.minecraft.resource.ResourcePack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Override the taskbar window icon after vanilla applies its default grass block icon. */
@Mixin(Window.class)
abstract class WindowIconMixin {
    @Inject(method = "setIcon", at = @At("TAIL"))
    private void cinder$applyTaskbarIcon(ResourcePack resources, Icons iconSet, CallbackInfo ci) {
        CinderWindowIcon.apply(((Window) (Object) this).getHandle());
    }
}
