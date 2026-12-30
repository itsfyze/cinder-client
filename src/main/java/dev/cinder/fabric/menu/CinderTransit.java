package dev.cinder.fabric.menu;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.*;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class CinderTransit {
    private static final Text WORKING = Text.translatable("menu.working");
    private static final Text[] PERCENT = new Text[101];

    private CinderTransit() {}

    public static boolean isMessage(Screen s) {
        return s.getClass() == MessageScreen.class || s.getClass() == DisconnectedScreen.class
                || s.getClass() == ReconfiguringScreen.class;
    }

    public static boolean ownsBackground(Screen s) {
        return s.getClass() == ConnectScreen.class || s.getClass() == ProgressScreen.class || isMessage(s);
    }

    public static void position(ButtonWidget button, int width, int height) {
        float u = CinderMenuArt.unit(width, height);
        int w = Math.min(width - 24, Math.round(145 * u)), h = Math.round(24 * u);
        int top = height / 2 + Math.round(77 * u);
        button.setDimensionsAndPosition(w, h, (width - w) / 2, Math.min(height - h - 8, top));
    }

    public static void status(DrawContext ctx, TextRenderer font, Text status, Text detail,
                              float progress, boolean action, int reserve) {
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        float u = CinderMenuArt.unit(w, h);
        int center = w / 2;
        int top = (h - reserve) / 2 - Math.round((action ? 105 : 84) * u);
        CinderMenuArt.brand(ctx, center, top, u);
        boolean measured = Float.isFinite(progress) && progress >= 0;
        int barY = top + Math.round(128 * u);
        int barWidth = Math.round(170 * u);
        CinderMenuArt.meter(ctx, center, barY, barWidth, Math.max(2, Math.round(3 * u)), progress);
        int y = top + Math.round(151 * u);
        var heading = CinderMenuArt.label(status == null ? WORKING : status);
        if (measured) {
            int percent = Math.clamp((int) (progress * 100), 0, 100);
            if (PERCENT[percent] == null) PERCENT[percent] = CinderMenuArt.detail(Text.literal(percent + "%"));
            int inset = Math.round(34 * u);
            CinderMenuArt.text(ctx, font, heading, center - barWidth / 2, y, barWidth - inset, CinderMenuArt.PAPER, u, false);
            var value = PERCENT[percent];
            int right = center + barWidth / 2 - Math.round(font.getWidth(value) * u);
            CinderMenuArt.text(ctx, font, value, right, y, inset, CinderMenuArt.LILAC, u, false);
        } else {
            CinderMenuArt.text(ctx, font, heading, center, y, w - 32, CinderMenuArt.PAPER, Math.max(.9f, u), true);
        }
        if (detail != null && !detail.equals(status)) {
            CinderMenuArt.text(ctx, font, CinderMenuArt.detail(detail), center, y + Math.round(17 * u),
                    w - 32, CinderMenuArt.LILAC, u, true);
        }
    }
}
