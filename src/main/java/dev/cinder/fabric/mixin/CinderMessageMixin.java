package dev.cinder.fabric.mixin;

import dev.cinder.fabric.menu.CinderMenuArt;
import dev.cinder.fabric.menu.CinderTransit;
import dev.cinder.fabric.ui.CinderOverlay;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.ReconfiguringScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.MultilineTextWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Mixin({DisconnectedScreen.class, ReconfiguringScreen.class, MessageScreen.class})
abstract class CinderMessageMixin extends Screen implements CinderOverlay {
    @Unique private List<OrderedText> cinder$reason = List.of();
    @Unique private int cinder$first, cinder$count, cinder$top, cinder$line;
    @Unique private float cinder$scale;
    @Unique private Text cinder$heading;

    protected CinderMessageMixin(Text title) { super(title); }

    @Inject(method = "refreshWidgetPositions", at = @At("TAIL"))
    private void cinder$arrange(CallbackInfo ci) {
        if (!CinderTransit.isMessage(this)) return;
        boolean error = (Object) this instanceof DisconnectedScreen;
        int actions = 0;
        float u = CinderMenuArt.unit(width, height);
        cinder$scale = Math.max(.93f, u);
        cinder$heading = CinderMenuArt.label(getTitle());
        for (var child : children()) {
            if (child instanceof ButtonWidget) actions++;
            if (child instanceof TextWidget text) text.visible = false;
            if (child instanceof MultilineTextWidget text) {
                text.visible = false;
                if (error) {
                    int measure = Math.min(360, (int) ((width - 44) / cinder$scale));
                    cinder$reason = textRenderer.wrapLines(CinderMenuArt.detail(text.getMessage()), measure);
                }
            }
        }
        int step = Math.round(29 * u);
        cinder$line = Math.round(13 * cinder$scale);
        int room = height - Math.round(145 * u) - actions * step;
        cinder$count = Math.min(cinder$reason.size(), Math.max(1, room / cinder$line));
        cinder$first = Math.clamp(cinder$first, 0, cinder$reason.size() - cinder$count);
        int total = Math.round(116 * u) + cinder$count * cinder$line + actions * step;
        cinder$top = Math.max(6, (height - total) / 2);
        int y = cinder$top + Math.round(116 * u) + cinder$count * cinder$line;
        for (var child : children()) {
            if (!(child instanceof ButtonWidget button)) continue;
            CinderTransit.position(button, width, height);
            if (error) {
                int bw = Math.min(width - 36, Math.round(182 * u));
                button.setDimensionsAndPosition(bw, Math.round(24 * u), (width - bw) / 2, y);
                y += step;
            }
        }
    }

    @Override public void render(DrawContext ctx, int x, int y, float delta) {
        if (CinderTransit.isMessage(this) && cinder$heading != null) {
            if ((Object) this instanceof DisconnectedScreen) cinder$error(ctx);
            else {
                if ((Object) this instanceof MessageScreen) CinderMenuArt.background(ctx);
                CinderTransit.status(ctx, textRenderer, getTitle(), null, Float.NaN,
                        (Object) this instanceof ReconfiguringScreen, 0);
            }
        }
        super.render(ctx, x, y, delta);
    }

    @Unique private void cinder$error(DrawContext ctx) {
        int mid = width / 2;
        float u = CinderMenuArt.unit(width, height);
        CinderMenuArt.brand(ctx, mid, cinder$top, u * .63f);
        CinderMenuArt.text(ctx, textRenderer, cinder$heading, mid, cinder$top + Math.round(84 * u),
                width - 28, CinderMenuArt.PAPER, u * 1.12f, true);
        int top = cinder$top + Math.round(98 * u);
        var stack = ctx.getMatrices();
        for (int i = 0; i < cinder$count; i++) {
            var row = cinder$reason.get(i + cinder$first);
            stack.pushMatrix();
            stack.translate(mid - textRenderer.getWidth(row) * cinder$scale / 2, top + i * cinder$line);
            stack.scale(cinder$scale, cinder$scale);
            ctx.drawText(textRenderer, row, 0, 0, CinderMenuArt.LILAC, false);
            stack.popMatrix();
        }
        int limit = cinder$reason.size() - cinder$count;
        if (limit > 0) {
            int x = mid + Math.min(width / 2 - 11, Math.round(190 * cinder$scale));
            int h = cinder$line * cinder$count;
            int thumb = Math.max(6, h * cinder$count / cinder$reason.size());
            int start = top + (h - thumb) * cinder$first / limit;
            ctx.fill(x, top, x + 2, top + h, 0xFF4A334F);
            ctx.fill(x, start, x + 2, start + thumb, CinderMenuArt.ORCHID);
        }
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double amount) {
        int max = cinder$reason.size() - cinder$count;
        if (max <= 0 || amount == 0) return super.mouseScrolled(x, y, horizontal, amount);
        int rows = Math.max(1, (int) Math.round(Math.abs(amount) * 3));
        cinder$first = Math.clamp(cinder$first + (amount < 0 ? rows : -rows), 0, max);
        return true;
    }

    @Override public boolean keyPressed(KeyInput key) {
        int max = cinder$reason.size() - cinder$count;
        if (max > 0 && (key.key() == GLFW.GLFW_KEY_PAGE_DOWN || key.key() == GLFW.GLFW_KEY_PAGE_UP)) {
            cinder$first = Math.clamp(cinder$first + (key.key() == GLFW.GLFW_KEY_PAGE_DOWN ? cinder$count : -cinder$count), 0, max);
            return true;
        }
        return super.keyPressed(key);
    }
}
