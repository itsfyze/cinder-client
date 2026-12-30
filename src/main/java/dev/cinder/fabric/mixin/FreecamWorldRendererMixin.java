package dev.cinder.fabric.mixin;
import dev.cinder.visuals.FreecamModule;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(WorldRenderer.class)
abstract class FreecamWorldRendererMixin {
   @Inject(method = "isRenderingReady", at = @At("HEAD"), cancellable = true)
   private void cinder$freecamEntitiesReady(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
      FreecamModule freecam = FreecamModule.active;
      if (freecam != null && freecam.active()) cir.setReturnValue(true);
   }
}
