package dev.cinder.fabric.mixin;
import dev.cinder.fabric.effects.LocalMovementParityRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
abstract class DonorBreakingCooldownMixin {
    @Shadow private int blockBreakingCooldown;
    @Inject(method = "tick",at = @At("HEAD"))
    private void cinder$clearLocalBreakDelay(CallbackInfo ci) {
        var client=MinecraftClient.getInstance();
        blockBreakingCooldown=LocalMovementParityRuntime.miningCooldown(client,blockBreakingCooldown);
    }
}
