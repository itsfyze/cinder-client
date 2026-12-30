package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.cinder.fabric.effects.IdentityCosmeticRuntime;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatHudLine.class)
abstract class CosmeticChatLineMixin {
    @Unique private GameProfile cinder$sender;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void cinder$captureSender(int tick, Text content, MessageSignatureData signature,
            MessageIndicator indicator, CallbackInfo callback) {
        cinder$sender = IdentityCosmeticRuntime.chatSender();
    }

    @ModifyExpressionValue(method = "breakLines", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/hud/ChatHudLine;content:Lnet/minecraft/text/Text;", opcode = org.objectweb.asm.Opcodes.GETFIELD))
    private Text cinder$displayChatAlias(Text original) {
        return IdentityCosmeticRuntime.chat(original, cinder$sender);
    }
}
