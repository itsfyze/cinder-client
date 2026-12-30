/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import dev.cinder.expansion.ExpansionBridge;
import dev.cinder.expansion.source.CreamyKeys;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public abstract class Beta4KeyboardMixin {
   @Inject(method = "onKey", at = @At("HEAD"), require = 0)
   private void cinder$beta4$creamyKeys(long window, int action, KeyInput input, CallbackInfo ci) {
      if (window == MinecraftClient.getInstance().getWindow().getHandle()) {
         try {
            CreamyKeys keys = ExpansionBridge.get(CreamyKeys.class);
            if (keys != null && keys.isActive()) {
               keys.onKey(input.key(), action);
            }
         } catch (RuntimeException e) {
            ExpansionBridge.LOG.error("Creamy Keys failed", e);
         }
      }
   }
}
