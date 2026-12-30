/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChatScreen.class)
public interface Beta4ChatScreenAccessor {
   @Accessor("chatField")
   TextFieldWidget cinder$beta4$chatField();
}
