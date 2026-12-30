package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
abstract class PlacementCooldownMixin {
    @Shadow private int itemUseCooldown;
    @Inject(method = "tick", at = @At("HEAD"))
    private void cinder$donorFastUse(CallbackInfo ci) {
        itemUseCooldown = dev.cinder.fabric.effects.LocalMovementParityRuntime.useCooldown((MinecraftClient)(Object)this,itemUseCooldown);
    }
    @Inject(method = "doItemUse", at = @At("RETURN"))
    private void cinder$placementDelay(CallbackInfo ci) {
        var client = (MinecraftClient) (Object) this;
        FabricVisualRuntime.recordVanillaUse();
        if (client.player != null && !client.player.isRiding() && client.interactionManager != null && !client.interactionManager.isBreakingBlock())
            itemUseCooldown = FabricVisualRuntime.placementDelay(client.player.getMainHandStack(), itemUseCooldown);
    }
}
