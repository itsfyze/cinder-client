package dev.cinder.fabric.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChatHud.class)
public interface CosmeticChatAccess {
    @Invoker("refresh")
    void cinder$refreshVisibleMessages();
}
