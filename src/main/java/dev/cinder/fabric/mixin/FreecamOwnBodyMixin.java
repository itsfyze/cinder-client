package dev.cinder.fabric.mixin;
import dev.cinder.visuals.FreecamModule;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Entity.class)
abstract class FreecamOwnBodyMixin {
   @Inject(method = "isInvisibleTo", at = @At("HEAD"), cancellable = true)
   private void cinder$freecamOwnBody(PlayerEntity viewer, CallbackInfoReturnable<Boolean> cir) {
      FreecamModule freecam = FreecamModule.active;
      if (freecam != null && freecam.active() && freecam.drawsSelf((Entity)(Object)this, viewer)) cir.setReturnValue(false);
   }
}
