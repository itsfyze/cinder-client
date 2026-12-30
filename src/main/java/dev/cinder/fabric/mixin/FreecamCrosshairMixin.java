package dev.cinder.fabric.mixin;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.cinder.visuals.FreecamModule;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(InGameHud.class)
abstract class FreecamCrosshairMixin {
   @ModifyExpressionValue(method = "renderCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/Perspective;isFirstPerson()Z"))
   private boolean cinder$freecamCrosshair(boolean firstPerson) {
      FreecamModule freecam = FreecamModule.active;
      return freecam != null && freecam.active() && freecam.showBody() && !firstPerson || firstPerson;
   }
}
