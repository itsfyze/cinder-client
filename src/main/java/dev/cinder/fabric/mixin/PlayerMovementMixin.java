package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(PlayerEntity.class)
abstract class PlayerMovementMixin {
    @Inject(method = "clipAtLedge", at = @At("RETURN"), cancellable = true)
    private void cinder$safeWalk(CallbackInfoReturnable<Boolean> cir) {
        if (FabricVisualRuntime.safeWalk((PlayerEntity) (Object) this)) cir.setReturnValue(true);
    }

    @ModifyArgs(method = "knockbackTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/Vec3d;multiply(DDD)Lnet/minecraft/util/math/Vec3d;"))
    private void cinder$keepSprintVelocity(Args args) {
        double multiplier = FabricVisualRuntime.attackSpeedMultiplier((PlayerEntity) (Object) this);
        args.set(0, multiplier);
        args.set(2, multiplier);
    }

    @Redirect(method = "knockbackTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerEntity;setSprinting(Z)V"))
    private void cinder$keepSprintState(PlayerEntity player, boolean sprinting) {
        if (sprinting || FabricVisualRuntime.stopSprintAfterAttack(player)) player.setSprinting(sprinting);
    }
}
