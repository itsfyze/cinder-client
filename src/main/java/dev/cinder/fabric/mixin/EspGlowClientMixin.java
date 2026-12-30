/* Glow outline routing adapted from Meteor Client, GPL-3.0, Copyright Meteor Development; commit 48030717dc0d4898a195a713fb048bf597fc5b54. */
package dev.cinder.fabric.mixin;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(MinecraftClient.class)
abstract class EspGlowClientMixin {
    @Inject(method = "hasOutline", at = @At("RETURN"), cancellable = true)
    private void cinder$outline(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && FabricVisualRuntime.espGlowColor(entity) != 0) cir.setReturnValue(true);
    }
}
