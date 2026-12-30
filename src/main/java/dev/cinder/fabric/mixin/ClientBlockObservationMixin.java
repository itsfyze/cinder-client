package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientWorld.class)
abstract class ClientBlockObservationMixin {
    @Inject(method = "updateListeners", at = @At("TAIL"))
    private void cinder$observeBlockChange(BlockPos pos, BlockState old, BlockState next, int flags, CallbackInfo ci) {
        FabricVisualRuntime.observeBlockChange((ClientWorld)(Object)this, pos, old, next);
    }
}
