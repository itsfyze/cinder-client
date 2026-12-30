package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.LocalMovementParityRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
abstract class DonorMovementMixin {
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Vec3d cinder$donorMotion(Vec3d movement, MovementType type, Vec3d original) {
        return LocalMovementParityRuntime.move((Entity)(Object)this,type,movement);
    }
}
