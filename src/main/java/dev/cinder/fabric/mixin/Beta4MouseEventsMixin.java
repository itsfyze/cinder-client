/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import dev.cinder.expansion.ExpansionBridge;
import dev.cinder.expansion.source.CreamyKeys;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public abstract class Beta4MouseEventsMixin {
   @Inject(method = "onMouseButton", at = @At("HEAD"), require = 0)
   private void cinder$beta4$mouseClickSound(long window, MouseInput input, int action, CallbackInfo ci) {
      if (window == MinecraftClient.getInstance().getWindow().getHandle()) {
         try {
            CreamyKeys keys = ExpansionBridge.get(CreamyKeys.class);
            if (keys != null && keys.isActive()) {
               keys.onMouse(input.button(), action);
            }
         } catch (RuntimeException e) {
            ExpansionBridge.LOG.error("Creamy Keys failed", e);
         }
      }
   }

}
