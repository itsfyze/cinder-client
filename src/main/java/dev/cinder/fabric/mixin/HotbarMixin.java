package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InGameHud.class)
abstract class HotbarMixin {
    @ModifyExpressionValue(method = "renderHotbarItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/item/ItemStack;getBobbingAnimationTime()I"))
    private int cinder$skipItemBounce(int ticks) {
        return FabricVisualRuntime.hotbarBobTicks(ticks);
    }
}


