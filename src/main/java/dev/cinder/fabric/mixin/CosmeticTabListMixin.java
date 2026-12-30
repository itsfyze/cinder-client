package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cinder.fabric.effects.IdentityCosmeticRuntime;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerListHud.class)
abstract class CosmeticTabListMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void cinder$tabAlias(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        var original = cir.getReturnValue();
        var replacement = IdentityCosmeticRuntime.name(entry.getProfile(), original, IdentityCosmeticRuntime.Context.TabList);
        if (replacement != original) cir.setReturnValue(replacement);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/PlayerListEntry;getSkinTextures()Lnet/minecraft/entity/player/SkinTextures;"))
    private SkinTextures cinder$tabSkin(PlayerListEntry entry, Operation<SkinTextures> original) {
        return IdentityCosmeticRuntime.skin(entry.getProfile(), original.call(entry));
    }
}
