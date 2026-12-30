/* Outline color hook adapted from Meteor Client, GPL-3.0, Copyright Meteor Development; commit 48030717dc0d4898a195a713fb048bf597fc5b54. */
package dev.cinder.fabric.mixin;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(EntityRenderer.class)
abstract class EspGlowEntityRendererMixin<T extends Entity, S extends EntityRenderState> {
    @Inject(method = "updateRenderState", at = @At("TAIL"))
    private void cinder$outlineColor(T entity, S state, float tickProgress, CallbackInfo ci) {
        ((dev.cinder.fabric.effects.EspEntityRenderState) state).cinder$setEntity(entity);
        int color = FabricVisualRuntime.espGlowColor(entity);
        if (color != 0) state.outlineColor = color;
    }
}
