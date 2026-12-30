package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPlayerEntity.class)
abstract class AuthorizedMovementMixin {
    @ModifyExpressionValue(method = "tickMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerAbilities;getFlySpeed()F"))
    private float cinder$verticalFlight(float original) {
        var fly = FabricVisualRuntime.fly();
        var local=(ClientPlayerEntity)(Object)this;
        float granted=fly == null ? original : fly.vertical(original,local);
        return dev.cinder.fabric.effects.LocalMovementParityRuntime.grantedFlightSpeed(local,granted);
    }
}
