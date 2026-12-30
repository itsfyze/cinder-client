package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.authlib.GameProfile;
import dev.cinder.fabric.effects.IdentityCosmeticRuntime;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.client.network.message.MessageHandler;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MessageHandler.class)
abstract class CosmeticMessageHandlerMixin {
    @WrapOperation(method = "processChatMessageInternal", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/ChatHud;addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V"))
    private void cinder$rememberSender(ChatHud hud, Text content, MessageSignatureData signature,
            MessageIndicator indicator, Operation<Void> addMessage, @Local(argsOnly = true) GameProfile sender) {
        IdentityCosmeticRuntime.withChatSender(sender, () -> addMessage.call(hud, content, signature, indicator));
    }
}
