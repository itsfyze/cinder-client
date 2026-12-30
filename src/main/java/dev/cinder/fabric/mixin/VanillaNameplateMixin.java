package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import dev.cinder.fabric.effects.IdentityCosmeticRuntime;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
abstract class VanillaNameplateMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V", at = @At("TAIL"))
    private void cinder$hideVanillaNameplate(PlayerLikeEntity entity, PlayerEntityRenderState state,
            float tickProgress, CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity player)) return;
        if (FabricVisualRuntime.hideVanillaNameTags()) {
            state.displayName = null;
            state.playerName = null;
        } else {
            state.displayName = IdentityCosmeticRuntime.name(player, state.displayName, IdentityCosmeticRuntime.Context.Nametag);
        }
    }
}
