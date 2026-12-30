package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cinder.fabric.effects.LocalMovementParityRuntime;
import net.minecraft.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Original Sober NoJumpDelayMixin field-write hook, private-world authority adapted. */
@Mixin(LivingEntity.class)
abstract class DonorJumpDelayMixin {
    @Shadow private int jumpingCooldown;
    @WrapOperation(method = "tickMovement", at = @At(value = "FIELD",
        target = "Lnet/minecraft/entity/LivingEntity;jumpingCooldown:I", opcode = Opcodes.PUTFIELD))
    private void cinder$rearm(LivingEntity self,int ticks,Operation<Void> original) {
        original.call(self,LocalMovementParityRuntime.rearm(self,jumpingCooldown,ticks));
    }
}
