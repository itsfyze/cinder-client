package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.cinder.fabric.effects.LocalVehicleRuntime;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class LocalVehicleAuthorityMixin {
    @ModifyReturnValue(method = "isLogicalSideForUpdatingMovement", at = @At("RETURN"))
    private boolean cinder$useIntegratedVehicleMovement(boolean original) {
        return original && !LocalVehicleRuntime.serverOwnsClientVehicle((Entity) (Object) this);
    }
}
