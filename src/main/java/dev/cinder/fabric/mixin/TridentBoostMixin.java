package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.TridentItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TridentItem.class)
abstract class TridentBoostMixin {
    // Mapped from SoberClient feature/TridentBoostMixin: preserve vanilla || allowOutOfWater
    // at both original weather checks. WrapOperation provides the actual player receiver.
    @WrapOperation(method = {"use", "onStoppedUsing"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerEntity;isTouchingWaterOrRain()Z"))
    private boolean cinder$allowDryRiptide(PlayerEntity player, Operation<Boolean> original) {
        return original.call(player) || dev.cinder.fabric.effects.LocalMovementParityRuntime.dryRiptide(player);
    }

    @WrapOperation(method = "onStoppedUsing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerEntity;addVelocity(DDD)V"))
    private void cinder$scaleRiptide(PlayerEntity player, double x, double y, double z, Operation<Void> original) {
        double factor = dev.cinder.fabric.effects.LocalMovementParityRuntime.riptideBoost(player);
        original.call(player, x * factor, y * factor, z * factor);
    }
}
