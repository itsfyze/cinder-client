package dev.cinder.fabric.menu;

import dev.cinder.fabric.ui.CinderUiTokens;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Shared artwork for the title and for the screens between worlds. */
public final class CinderMenuArt {
    public static final int PAPER = 0xFFF8F1FF;
    public static final int LILAC = 0xFFCCBBD8;
    public static final int EMBER = 0xFFFF9557;
    public static final int ORCHID = 0xFFCC8BFF;
    private static final Identifier WAVE = texture("clean_wave");
    private static final Identifier LOGO = texture("logo");
    private static final Identifier NAME = texture("title_wordmark");
    private static final Identifier SUB = texture("subtitle_wordmark");
    private static final Identifier STRIP = texture("connect_bar_fill");
    private static final StyleSpriteSource.Font LABEL = new StyleSpriteSource.Font(Identifier.of("cinder", "title_menu"));
    private static final StyleSpriteSource.Font SMALL = new StyleSpriteSource.Font(Identifier.of("cinder", "connect_status"));

    private CinderMenuArt() {}

    static Identifier texture(String name) {
        return Identifier.of("cinder", "textures/gui/title/" + name + ".png");
    }

    public static Text label(Text text) { return text.copy().styled(s -> s.withFont(LABEL)); }
    public static Text detail(Text text) { return text.copy().styled(s -> s.withFont(SMALL)); }

    public static float unit(int width, int height) {
        return Math.clamp(Math.min(width / 424f, height / 360f), .79f, 3.5f);
    }

    public static void background(DrawContext ctx) {
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        double cover = Math.max(w / 1671.0, h / 941.0);
        int cw = (int) Math.ceil(1671 * cover), ch = (int) Math.ceil(941 * cover);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, WAVE, (w - cw) / 2, (h - ch) / 2,
                0f, 0f, cw, ch, 1671, 941, 1671, 941);
    }

    public static void brand(DrawContext ctx, int center, int top, float u) {
        int h = Math.round(73 * u), w = Math.round(58 * u);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, center - w / 2, top, 0f, 0f, w, h, 256, 320, 256, 320);
        w = Math.round(146 * u);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, NAME, center - w / 2, top + Math.round(75 * u), 0f, 0f,
                w, Math.round(22 * u), 1200, 180, 1200, 180);
        w = Math.round(130 * u);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, SUB, center - w / 2, top + Math.round(96 * u), 0f, 0f,
                w, Math.round(14 * u), 900, 96, 900, 96);
    }

    public static void text(DrawContext ctx, TextRenderer font, Text text, int x, int centerY, int limit,
                            int color, float scale, boolean centered) {
        int measured = font.getWidth(text);
        if (measured == 0 || limit < 1) return;
        float actual = Math.min(scale, limit / (float) measured);
        var mat = ctx.getMatrices();
        mat.pushMatrix();
        mat.translate(centered ? x - measured * actual / 2 : x, centerY - 4.5f * actual);
        mat.scale(actual, actual);
        ctx.drawText(font, text, 0, 0, color, false);
        mat.popMatrix();
    }

    public static void action(DrawContext ctx, int x, int y, int width, int height, float heat, boolean down, boolean active) {
        int edge = CinderUiTokens.lerpColor(0xFF4A334F, ORCHID, heat);
        int body = CinderUiTokens.lerpColor(0xFF1D1026, 0xFF382044, heat);
        CinderUiTokens.cut(ctx, x, y, width, height, active ? edge : 0xFF36283D);
        CinderUiTokens.cut(ctx, x + 1, y + 1, width - 2, height - 2, !active ? 0xFF160D1B : down ? 0xFF4C2849 : body);
        if (heat > .02f) {
            int segment = Math.round((height - 6) * heat);
            int half = y + height / 2;
            ctx.fill(x, half - segment / 2, x + Math.max(1, height / 14), half + (segment + 1) / 2, EMBER);
        }
    }

    public static void meter(DrawContext ctx, int center, int y, int width, int height, float value) {
        int x = center - width / 2;
        ctx.fill(x, y, x + width, y + height, 0xFF412D49);
        if (Float.isFinite(value) && value >= 0) {
            float fraction = Math.min(value, 1f);
            int filled = Math.round(width * fraction);
            if (filled > 0) ctx.drawTexture(RenderPipelines.GUI_TEXTURED, STRIP, x, y, 18f, 16f,
                    filled, height, Math.max(1, Math.round(fraction * 604)), 8, 640, 40);
        } else {
            // A moving cluster has no leading edge that can be mistaken for completed work.
            double t = System.nanoTime() * 0.0000000027;
            int size = Math.max(height, 2);
            for (int i = 0; i < 3; i++) {
                double shift = Math.sin(t);
                int cx = center + (int) Math.round((width / 2 - size * 4) * shift) + (i - 1) * size * 2;
                ctx.fill(cx, y - 1, cx + size, y + height + 1, i == 0 ? EMBER : i == 1 ? 0xFFFF5688 : ORCHID);
            }
        }
    }
}
