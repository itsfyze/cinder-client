package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.cinder.fabric.effects.LocalJesusRuntime;
import net.minecraft.block.PowderSnowBlock;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PowderSnowBlock.class)
abstract class JesusPowderSnowMixin {
    @ModifyReturnValue(method = "canWalkOnPowderSnow", at = @At("RETURN"))
    private static boolean cinder$walkOnPowderSnow(boolean original, Entity entity) {
        return original || LocalJesusRuntime.powderSnow(entity);
    }
}
