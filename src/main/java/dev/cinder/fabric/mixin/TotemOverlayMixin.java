package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
abstract class TotemOverlayMixin {
    @Shadow private int floatingItemTimer;
    @Unique private int cinder$duration = 40;

    @Inject(method = "setFloatingItem", at = @At("TAIL"))
    private void cinder$scaleTotemDuration(ItemStack stack, Random random, CallbackInfo ci) {
        cinder$duration = stack.isOf(Items.TOTEM_OF_UNDYING)
                ? FabricVisualRuntime.totemTimer(floatingItemTimer) : floatingItemTimer;
        floatingItemTimer = cinder$duration;
    }

    @ModifyConstant(method = "renderFloatingItem", constant = @Constant(intValue = 40))
    private int cinder$animationStart(int vanilla) {
        return cinder$duration;
    }

    @ModifyConstant(method = "renderFloatingItem", constant = @Constant(floatValue = 40))
    private float cinder$normalizeAnimation(float vanilla) {
        return cinder$duration;
    }
}

