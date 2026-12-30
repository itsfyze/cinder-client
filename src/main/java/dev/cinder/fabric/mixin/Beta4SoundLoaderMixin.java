/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import dev.cinder.expansion.source.KeySynth;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.util.Identifier;
import net.minecraft.client.sound.StaticSound;
import net.minecraft.client.sound.SoundLoader;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundLoader.class)
public abstract class Beta4SoundLoaderMixin {
   @Shadow
   @Final
   private Map<Identifier, CompletableFuture<StaticSound>> loadedSounds;

   @Inject(method = "loadStatic(Lnet/minecraft/util/Identifier;)Ljava/util/concurrent/CompletableFuture;", at = @At("HEAD"), cancellable = true)
   private void cinder$beta4$keySounds(Identifier id, CallbackInfoReturnable<CompletableFuture<StaticSound>> cir) {
      if (KeySynth.handles(id)) {
         cir.setReturnValue(this.loadedSounds.computeIfAbsent(id, key -> CompletableFuture.completedFuture(KeySynth.create(key))));
      }
   }
}
