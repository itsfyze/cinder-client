package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client-only presentation override, applied to the vanilla time getter. */
@Mixin(World.class)
abstract class WorldTimeMixin {
    @Inject(method = "getTimeOfDay", at = @At("RETURN"), cancellable = true)
    private void cinder$clientTime(CallbackInfoReturnable<Long> cir) {
        if ((Object) this instanceof ClientWorld) {
            cir.setReturnValue(FabricVisualRuntime.visualTimeOfDay(cir.getReturnValue()));
        }
    }
}
