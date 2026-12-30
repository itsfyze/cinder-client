package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ClientPlayerEntity.class)
abstract class MovementSlowMixin {
    @Shadow private float getActiveItemSpeedMultiplier() { throw new AssertionError(); }
    @Redirect(method = "applyMovementSpeedFactors", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getActiveItemSpeedMultiplier()F"))
    private float cinder$itemSlowdown(ClientPlayerEntity player) {
        return FabricVisualRuntime.itemSlowdown(getActiveItemSpeedMultiplier());
    }
}
