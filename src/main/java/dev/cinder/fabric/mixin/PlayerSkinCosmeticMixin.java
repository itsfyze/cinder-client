package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.IdentityCosmeticRuntime;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
abstract class PlayerSkinCosmeticMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void cinder$localSkin(CallbackInfoReturnable<SkinTextures> cir) {
        var player = (AbstractClientPlayerEntity) (Object) this;
        var original = cir.getReturnValue();
        var replacement = IdentityCosmeticRuntime.skin(player.getGameProfile(), original);
        if (replacement != original) cir.setReturnValue(replacement);
    }
}
