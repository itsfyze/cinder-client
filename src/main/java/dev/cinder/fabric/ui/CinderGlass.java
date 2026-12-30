package dev.cinder.fabric.ui;

import net.minecraft.client.gui.DrawContext;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Shared card and pill shapes for notifications and HUD widgets. Callers supply their own colours. */
public final class CinderGlass {
    /** True in the linear-style build, where processResources writes cinder-gui-style.txt. */
    public static final boolean LINEAR = "linear".equals(readStyle());

    private CinderGlass() {}

    private static String readStyle() {
        try (var in = CinderGlass.class.getClassLoader().getResourceAsStream("cinder-gui-style.txt")) {
            return in == null ? "classic" : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            return "classic";
        }
    }

    /**
     * Draws a rounded card: a shadow offset two pixels down, a one-pixel rim, then the fill inset by one pixel.
     * Colours are used as given, so callers keep their own palette and pass pre-faded values for animation.
     */
    public static void card(DrawContext context, int x, int y, int w, int h, int radius, int shadow, int rim, int fill) {
        if (w <= 0 || h <= 0) return;
        int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        round(context, x, y + 2, w, h, r, shadow);
        round(context, x, y, w, h, r, rim);
        round(context, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
    }

    /** Draws a fully rounded pill, used for headers, badges, progress bars and highlights. */
    public static void pill(DrawContext context, int x, int y, int w, int h, int color) {
        round(context, x, y, w, h, Math.min(w, h) / 2, color);
    }

    /**
     * Liquid-glass surface: a soft drop shadow, a rim, a fill that fades from top to bottom,
     * and a specular sheen across the upper part with a bright top edge.
     * All colours come from the caller; the sheen is white at reduced alpha.
     */
    public static void glass(DrawContext context, int x, int y, int w, int h, int radius, int top, int bottom, int rim) {
        if (w <= 6 || h <= 6) return;
        int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        round(context, x - 1, y + 3, w + 2, h + 2, r + 1, 0x2A000000);
        round(context, x - 2, y + 5, w + 4, h + 4, r + 2, 0x14000000);
        round(context, x, y, w, h, r, rim);
        gradient(context, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), top, bottom);
        gradient(context, x + 1, y + 1, w - 2, (h - 2) * 2 / 5, Math.max(0, r - 1), 0x1EFFFFFF, 0x00FFFFFF);
        context.fill(x + r, y, x + w - r, y + 1, 0x40FFFFFF);
    }

    /** Fills a rectangle with rounded corners, approximated per row. */
    public static void round(DrawContext context, int x, int y, int w, int h, int r, int color) {
        gradient(context, x, y, w, h, r, color, color);
    }

    /** Rounded fill whose colour is interpolated from top to bottom, per row. */
    public static void gradient(DrawContext context, int x, int y, int w, int h, int r, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        int radius = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int row = 0; row < h; row++) {
            int color = mix(top, bottom, h > 1 ? (double) row / (h - 1) : 0.0);
            if ((color >>> 24) == 0) continue;
            int inset = 0;
            if (row < radius) inset = cornerInset(radius, row);
            else if (row >= h - radius) inset = cornerInset(radius, h - row - 1);
            if (w - inset * 2 > 0) context.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }

    private static int mix(int from, int to, double t) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = (from >>> shift) & 0xFF;
            int b = (to >>> shift) & 0xFF;
            result |= (int) Math.round(a + (b - a) * t) << shift;
        }
        return result;
    }

    private static int cornerInset(int r, int distance) {
        double dy = distance + 0.5;
        double dx = Math.sqrt(Math.max(0, r * r - (r - dy) * (r - dy)));
        return (int) Math.round(r - dx);
    }
}
