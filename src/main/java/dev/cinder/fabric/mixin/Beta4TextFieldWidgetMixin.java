/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.cinder.expansion.source.AnimatedTyping;
import dev.cinder.fabric.ui.CinderTheme;
import dev.cinder.fabric.ui.CinderUiTokens;
import dev.cinder.fabric.ui.CinderOverlay;
import net.minecraft.util.Util;
import net.minecraft.util.Identifier;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextFieldWidget.class)
public abstract class Beta4TextFieldWidgetMixin {
   @Shadow
   private String text;
   @Shadow
   private int firstCharacterIndex;
   @Shadow
   private int selectionStart;
   @Unique
   private String cinder$beta4$lastText;
   @Unique
   private long[] cinder$beta4$times;
   @Unique
   private float cinder$beta4$caret = Float.NaN;
   @Unique
   private long cinder$beta4$caretFrame;

   @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
           target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
   private void cinder$fieldFrame(DrawContext ctx, RenderPipeline pipeline, Identifier texture,
                                  int x, int y, int w, int h, Operation<Void> original) {
       var screen = net.minecraft.client.MinecraftClient.getInstance().currentScreen;
       var field = (TextFieldWidget) (Object) this;
       if (!(screen instanceof CinderOverlay) || !screen.children().contains(field)) {
           original.call(ctx, pipeline, texture, x, y, w, h);
           return;
       }
       int border = field.isFocused() ? CinderTheme.readable() : field.isHovered() ? 0xFF655F75 : 0xFF413D4D;
       CinderUiTokens.cut(ctx, x, y, w, h, border);
       CinderUiTokens.cut(ctx, x + 1, y + 1, w - 2, h - 2, 0xFF111016);
   }

   @Inject(method = "renderWidget", at = @At("HEAD"), require = 0)
   private void cinder$beta4$trackTyping(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
       if (!AnimatedTyping.applies((TextFieldWidget)(Object)this)) {
          this.cinder$beta4$lastText = null;
          this.cinder$beta4$times = null;
          this.cinder$beta4$caret = Float.NaN;
          this.cinder$beta4$caretFrame = 0L;
          return;
       }
       this.cinder$beta4$times = AnimatedTyping.track(this.cinder$beta4$lastText, this.text, this.cinder$beta4$times, true);
      this.cinder$beta4$lastText = this.text;
   }

   @WrapOperation(
      method = "renderWidget",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;IIIZ)V", ordinal = 0),
      require = 0
   )
   private void cinder$beta4$typedBefore(DrawContext context, TextRenderer renderer, OrderedText value, int x, int y, int color, boolean shadow, Operation<Void> original) {
      if (this.cinder$beta4$times != null && AnimatedTyping.applies((TextFieldWidget)(Object)this)) {
         AnimatedTyping.draw(context, renderer, value, x, y, color, shadow, this.cinder$beta4$times, this.firstCharacterIndex);
      } else {
         original.call(new Object[]{context, renderer, value, x, y, color, shadow});
      }
   }

   @WrapOperation(
      method = "renderWidget",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;IIIZ)V", ordinal = 1),
      require = 0
   )
   private void cinder$beta4$typedAfter(DrawContext context, TextRenderer renderer, OrderedText value, int x, int y, int color, boolean shadow, Operation<Void> original) {
      if (this.cinder$beta4$times != null && AnimatedTyping.applies((TextFieldWidget)(Object)this)) {
         AnimatedTyping.draw(context, renderer, value, x, y, color, shadow, this.cinder$beta4$times, this.selectionStart);
      } else {
         original.call(new Object[]{context, renderer, value, x, y, color, shadow});
      }
   }

   @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"), require = 0)
   private void cinder$beta4$cursorBar(DrawContext context, int x1, int y1, int x2, int y2, int color, Operation<Void> original) {
      float offset = this.cinder$beta4$glide(x1);
      if (offset == 0.0F) {
         original.call(new Object[]{context, x1, y1, x2, y2, color});
      } else {
          context.getMatrices().pushMatrix();
          try {
             context.getMatrices().translate(offset, 0.0F);
             original.call(new Object[]{context, x1, y1, x2, y2, color});
          } finally { context.getMatrices().popMatrix(); }
      }
   }

   @WrapOperation(
      method = "renderWidget",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;IIIZ)V", ordinal = 1),
      require = 0
   )
   private void cinder$beta4$cursorEnd(DrawContext context, TextRenderer renderer, String value, int x, int y, int color, boolean shadow, Operation<Void> original) {
      float offset = this.cinder$beta4$glide(x);
      if (offset == 0.0F) {
         original.call(new Object[]{context, renderer, value, x, y, color, shadow});
      } else {
          context.getMatrices().pushMatrix();
          try {
             context.getMatrices().translate(offset, 0.0F);
             original.call(new Object[]{context, renderer, value, x, y, color, shadow});
          } finally { context.getMatrices().popMatrix(); }
      }
   }

   @Unique
   private float cinder$beta4$glide(int target) {
      if (AnimatedTyping.applies((TextFieldWidget)(Object)this) && AnimatedTyping.smoothCursor()) {
         long now = Util.getMeasuringTimeMs();
         this.cinder$beta4$caret = AnimatedTyping.glide(this.cinder$beta4$caret, target, this.cinder$beta4$caretFrame, now);
         this.cinder$beta4$caretFrame = now;
         return this.cinder$beta4$caret - target;
      } else {
         this.cinder$beta4$caret = Float.NaN;
         return 0.0F;
      }
   }
}
