package dev.cinder.fabric.ui;

public final class CinderTheme {
    public static final int DEFAULT_RGB = 0x828FFF;
    public static final int BG_PRIMARY = 0xFF101113;
    public static final int BG_SECONDARY = 0xFF17181B;
    public static final int BG_ELEVATED = 0xFF1D1E22;
    public static final int BG_HOVER = 0xFF25262B;
    public static final int PANEL = BG_SECONDARY;
    public static final int INSET = BG_ELEVATED;
    public static final int BORDER = 0xFF2B2D33;
    public static final int TEXT = 0xFFF0F0F2;
    public static final int MUTED = 0xFFA0A2AA;
    public static final int SUBTLE = 0xFF686B74;

    private static int committed = DEFAULT_RGB;
    private static Palette palette = palette(DEFAULT_RGB);

    private CinderTheme() {}

    public static int rgb() { return palette.rgb; }
    public static int accent() { return palette.accent; }
    public static int readable() { return palette.readable; }
    public static int selection() { return palette.selection; }
    public static int accentText() { return palette.accentText; }
    public static int translucent(int opacity) { return (Math.clamp(opacity, 0, 255) << 24) | palette.rgb; }

    public static void preview(int rgb) {
        int masked = rgb & 0xFFFFFF;
        if (masked != palette.rgb) palette = palette(masked);
    }

    public static void commit(int rgb) {
        committed = rgb & 0xFFFFFF;
        preview(committed);
    }

    public static void cancelPreview() { preview(committed); }

    private static Palette palette(int rgb) {
        int readable = rgb;
        while (contrast(readable, INSET) < 4.5) readable = mix(readable, 0xFFFFFF, .12);
        int text = contrast(rgb, 0xFFFFFF) >= contrast(rgb, 0x000000) ? 0xFFFFFFFF : 0xFF000000;
        return new Palette(rgb, 0xFF000000 | rgb, 0xFF000000 | readable,
                0xFF000000 | mix(BG_HOVER, rgb, .18), text);
    }

    private static int mix(int start, int end, double amount) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = start >> shift & 255, to = end >> shift & 255;
            result |= (int) Math.round(from + (to - from) * amount) << shift;
        }
        return result;
    }

    private static double contrast(int first, int second) {
        double a = luminance(first), b = luminance(second);
        return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
    }

    private static double luminance(int color) {
        return channel(color >> 16 & 255) * .2126 + channel(color >> 8 & 255) * .7152 + channel(color & 255) * .0722;
    }

    private static double channel(int channel) {
        double value = channel / 255.0;
        return value <= .04045 ? value / 12.92 : Math.pow((value + .055) / 1.055, 2.4);
    }

    private record Palette(int rgb, int accent, int readable, int selection, int accentText) {}
}
