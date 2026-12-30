package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.cinder.fabric.effects.LocalElytraRuntime;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class LocalElytraMixin {
    @ModifyReturnValue(method = "calcGlidingVelocity", at = @At("RETURN"))
    private Vec3d cinder$authorizedGlidingVelocity(Vec3d original) {
        return LocalElytraRuntime.velocity((LivingEntity) (Object) this, original);
    }
}
