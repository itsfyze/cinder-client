package dev.cinder.fabric.ui;

/** Centralized design tokens for Cinder 1.5.2 UI. */
public final class CinderUiTokens {
    public static void cut(net.minecraft.client.gui.DrawContext ctx, int x, int y, int w, int h, int color) {
        if (w < 1 || h < 1) return;
        if (w < 7 || h < 7) {
            ctx.fill(x, y, x + w, y + h, color);
            return;
        }
        ctx.fill(x + 2, y, x + w - 2, y + 1, color);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 2, color);
        ctx.fill(x, y + 2, x + w, y + h - 2, color);
        ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
        ctx.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }

    public static float approach(float current, boolean target, float seconds) {
        return current + ((target ? 1f : 0f) - current) * (1f - (float) Math.exp(-Math.clamp(seconds, 0f, .1f) * 23));
    }

    // Palette (defaults; accent remains theme-driven)
    public static final int BG_PRIMARY = CinderTheme.BG_PRIMARY;
    public static final int BG_SECONDARY = CinderTheme.BG_SECONDARY;
    public static final int BG_ELEVATED = CinderTheme.BG_ELEVATED;
    public static final int BG_HOVER = CinderTheme.BG_HOVER;
    public static final int BORDER = CinderTheme.BORDER;
    public static final int BORDER_SUBTLE = 0xFF23252A;
    public static final int TEXT_PRIMARY = CinderTheme.TEXT;
    public static final int TEXT_SECONDARY = CinderTheme.MUTED;
    public static final int TEXT_MUTED = CinderTheme.SUBTLE;
    public static final int ACCENT_DEFAULT = 0xFF000000 | CinderTheme.DEFAULT_RGB;

    // Spacing (4px grid)
    public static final int S2 = 2;
    public static final int S4 = 4;
    public static final int S6 = 6;
    public static final int S8 = 8;
    public static final int S12 = 12;
    public static final int S16 = 16;
    public static final int S20 = 20;
    public static final int S24 = 24;

    // Radii
    public static final int R4 = 4;
    public static final int R6 = 6;
    public static final int R8 = 8;

    // Control heights
    public static final int H_ROW = 28;
    public static final int H_CONTROL = 24;
    public static final int H_INPUT = 26;

    // Animation ms
    public static final int ANIM_HOVER = 90;
    public static final int ANIM_TOGGLE = 120;
    public static final int ANIM_DROPDOWN = 140;
    public static final int ANIM_INSPECTOR = 160;
    public static final int ANIM_SCREEN = 180;

    private CinderUiTokens() {}

    public static int accent() { return CinderTheme.readable(); }
    public static int accentFill() { return CinderTheme.accent(); }
    public static int accentText() { return CinderTheme.accentText(); }
    public static int selection() { return withAlpha(CinderTheme.rgb(), 0x2A); }

    public static int withAlpha(int rgb, int alpha) {
        return (Math.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    public static int lerpColor(int from, int to, float t) {
        t = Math.clamp(t, 0f, 1f);
        int a = lerp((from >>> 24) & 255, (to >>> 24) & 255, t);
        int r = lerp((from >>> 16) & 255, (to >>> 16) & 255, t);
        int g = lerp((from >>> 8) & 255, (to >>> 8) & 255, t);
        int b = lerp(from & 255, to & 255, t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int lerp(int a, int b, float t) { return Math.round(a + (b - a) * t); }
}
