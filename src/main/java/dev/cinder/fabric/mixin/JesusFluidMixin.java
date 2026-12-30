package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.cinder.fabric.effects.LocalJesusRuntime;
import net.minecraft.entity.LivingEntity;
import net.minecraft.fluid.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class JesusFluidMixin {
    @ModifyReturnValue(method = "canWalkOnFluid", at = @At("RETURN"))
    private boolean cinder$walkOnFluid(boolean original, FluidState fluid) {
        return original || LocalJesusRuntime.canWalkOnFluid((LivingEntity) (Object) this, fluid);
    }
}
