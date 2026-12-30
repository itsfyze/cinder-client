package dev.cinder.fabric.menu;

import dev.cinder.fabric.ui.CinderUiTokens;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

public final class CinderTitleScreen extends TitleScreen {
    public static boolean cinder$uiReady;
    private static final Text RELEASE_LABEL = Text.literal(FabricLoader.getInstance().getModContainer("cinder")
            .map(mod -> mod.getMetadata().getName()).orElse("Cinder 1.5.2"));
    private static final Text VERSION = CinderMenuArt.detail(RELEASE_LABEL);
    private final List<MenuAction> buttons = new ArrayList<>(5);
    private float unit;
    private int brandY;
    private long lastFrame;
    private MenuAction pending;
    private boolean keyboardNavigation;
    private double lastMouseX = Double.NaN, lastMouseY = Double.NaN;

    public CinderTitleScreen() { super(); }

    @Override protected void init() {
        clearChildren();
        buttons.clear();
        pending = null;
        unit = CinderMenuArt.unit(width, height);
        int w = Math.min(width - 24, Math.round(178 * unit));
        int h = Math.round(27 * unit), gap = Math.round(5 * unit);
        int foot = Math.round(23 * unit);
        int x = (width - w) / 2;
        int y = (height - (3 * h + 4 * gap + foot) + Math.round(124 * unit)) / 2;
        brandY = y - Math.round(125 * unit);
        add(x, y, w, h, Text.translatable("menu.singleplayer"), () -> client.setScreen(new SelectWorldScreen(this)), 0);
        add(x, y + h + gap, w, h, Text.translatable("menu.multiplayer"), () -> client.setScreen(new MultiplayerScreen(this)), 1);
        add(x, y + 2 * (h + gap), w, h, Text.literal("Realms"), () -> client.setScreen(new RealmsMainScreen(this)), 2);
        int bottom = y + 3 * h + 4 * gap;
        int split = (w - gap) / 2;
        add(x, bottom, split, foot, Text.translatable("menu.options"), () -> client.setScreen(new OptionsScreen(this, client.options)), 3);
        add(x + split + gap, bottom, w - split - gap, foot, Text.translatable("menu.quit"), () -> client.scheduleStop(), 4);
        lastFrame = System.nanoTime();
    }

    private void add(int x, int y, int w, int h, Text text, Runnable action, int index) {
        buttons.add(addDrawableChild(new MenuAction(x, y, w, h, text, action, index)));
    }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        CinderMenuArt.background(ctx);
        drawDust(ctx);
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        cinder$uiReady = true;
        CinderMenuArt.brand(ctx, width / 2, brandY, unit);
        int pad = Math.round(10 * unit);
        CinderMenuArt.text(ctx, textRenderer, VERSION, pad, height - pad - 3, width / 3,
                CinderMenuArt.LILAC, Math.max(.9f, unit * .9f), false);
        long now = System.nanoTime();
        float seconds = (now - lastFrame) / 1_000_000_000f;
        lastFrame = now;
        for (var button : buttons) {
            boolean hot = keyboardNavigation ? button.isFocused() : button.isMouseOver(mx, my);
            button.heat = CinderUiTokens.approach(button.heat, hot || button == pending, seconds);
            button.render(ctx, mx, my, delta);
        }
    }

    @Override public void tick() {
        super.tick();
        if (pending != null && System.nanoTime() >= pending.pressedUntil) {
            var next = pending;
            pending = null;
            if (next.active) next.action.run();
        }
    }

    @Override public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_TAB || key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN ||
                key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) keyboardNavigation = true;
        return super.keyPressed(input);
    }
    @Override public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
        keyboardNavigation = false;
        return super.mouseClicked(click, doubled);
    }
    @Override public void mouseMoved(double x, double y) {
        if (!Double.isNaN(lastMouseX) && (Math.abs(x-lastMouseX) > 0.5 || Math.abs(y-lastMouseY) > 0.5)) keyboardNavigation = false;
        lastMouseX = x; lastMouseY = y;
        super.mouseMoved(x, y);
    }
    // Relative clock, independent of the render FPS. Avoid whole-pixel jumps by
    // distributing each glowing dust point across neighboring pixels.
    private final long dustEpochNanos = System.nanoTime();

    private void drawDust(DrawContext ctx) {
        double seconds = (System.nanoTime() - dustEpochNanos) * 1.0e-9;
        double spanX = Math.max(1, width) + 24.0;
        double spanY = Math.max(1, height) + 24.0;
        for (int i = 0; i < 32; i++) {
            double phase = i * 2.399963229728653;
            double depth = 0.38 + dustSeed(i, 19.71) * 0.75;
            double individuality = dustSeed(i, 38.17);
            // Continuous sideways airflow at roughly 25-47 GUI pixels/second,
            // plus a slow gust and gentle vertical eddy. No tick-based stepping.
            double wind = (12.0 + 19.0 * depth + individuality * 5.0) * seconds
                    + (3.0 + depth * 3.0) * Math.sin(seconds * (0.16 + individuality * 0.17) + phase)
                    + 3.0 * Math.sin(seconds * 0.11);
            double rise = (individuality - 0.5) * 3.0 * seconds
                    - (1.0 + depth * 2.0) * Math.sin(seconds * (0.13 + individuality * 0.15) + phase * 0.7);
            double x = positiveMod(dustSeed(i, 12.9898) * spanX + wind, spanX) - 12.0;
            double y = positiveMod(dustSeed(i, 78.233) * spanY - rise, spanY) - 12.0;
            if (x < -3 || y < -3 || x >= width + 3 || y >= height + 3) continue;

            double opacity = 0.83 + 0.17 * Math.sin(seconds * 0.65 + phase);
            double edge = Math.min(1.0, Math.min(Math.min(x + 5.0, width + 5.0 - x),
                    Math.min(y + 5.0, height + 5.0 - y)) / 6.0);
            int alpha = (int) Math.round((20 + 28 * depth) * opacity * Math.max(0.0, edge));
            int rgb = (i % 5 == 0) ? 0xFFB67B : (i % 3 == 0) ? 0xF6C7F9 : 0xD8B6F4;

            // Fine tapered trail points left, so dust visibly flows in the wind.
            if (depth > 0.9) subpixelDust(ctx, x - depth * 2.4, y + 0.2, alpha * 0.20, rgb);
            subpixelDust(ctx, x, y, alpha, rgb);
            if (depth > 1.02) subpixelDust(ctx, x + 0.55, y + 0.3, alpha * 0.38, rgb);
        }
    }

    private static double dustSeed(int i, double salt) {
        double value = Math.sin((i + 1) * salt) * 43758.5453;
        return value - Math.floor(value);
    }

    private static double positiveMod(double x, double size) {
        double value = x % size;
        return value < 0 ? value + size : value;
    }

    /** Bilinear alpha coverage makes even sub-pixel movement change every frame. */
    private static void subpixelDust(DrawContext ctx, double x, double y, double alpha, int rgb) {
        if (alpha <= 0.5) return;
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        double fx = x - ix;
        double fy = y - iy;
        dustPoint(ctx, ix, iy, alpha * (1.0 - fx) * (1.0 - fy), rgb);
        dustPoint(ctx, ix + 1, iy, alpha * fx * (1.0 - fy), rgb);
        dustPoint(ctx, ix, iy + 1, alpha * (1.0 - fx) * fy, rgb);
        dustPoint(ctx, ix + 1, iy + 1, alpha * fx * fy, rgb);
    }

    private static void dustPoint(DrawContext ctx, int x, int y, double alpha, int rgb) {
        int coverage = Math.min(255, (int) Math.round(alpha));
        if (coverage > 0) ctx.fill(x, y, x + 1, y + 1, (coverage << 24) | rgb);
    }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean shouldPause() { return false; }

    // Each glyph is an eleven-pixel grid. Rows are drawn as runs at the current menu scale.
    private static final int[][] GLYPHS = {
            {0x020,0x0D8,0x306,0x401,0x587,0x4F9,0x421,0x421,0x326,0x0F8,0x020},
            {0x000,0x7FF,0x401,0x481,0x7FF,0x000,0x7FF,0x401,0x481,0x7FF,0x000},
            {0x020,0x020,0x070,0x0D8,0x18C,0x707,0x18C,0x0D8,0x070,0x020,0x020},
            {0x000,0x100,0x7FF,0x100,0x008,0x7FF,0x008,0x080,0x7FF,0x080,0x000},
            {0x020,0x128,0x224,0x421,0x421,0x421,0x401,0x401,0x202,0x104,0x0F8}
    };

    private final class MenuAction extends ClickableWidget {
        private final Runnable action;
        private final int index;
        private long pressedUntil;
        private float heat;

        MenuAction(int x, int y, int w, int h, Text text, Runnable action, int index) {
            super(x, y, w, h, index < 3 ? CinderMenuArt.label(text) : CinderMenuArt.detail(text));
            this.action = action;
            this.index = index;
        }

        private void queuePress() {
            if (active && pending == null) {
                pending = this;
                pressedUntil = System.nanoTime() + 55_000_000L;
            }
        }

        @Override public void onClick(net.minecraft.client.gui.Click click, boolean doubled) { queuePress(); }

        @Override public boolean keyPressed(KeyInput key) {
            if (isFocused() && (key.key() == GLFW.GLFW_KEY_ENTER || key.key() == GLFW.GLFW_KEY_KP_ENTER
                    || key.key() == GLFW.GLFW_KEY_SPACE)) {
                queuePress();
                return true;
            }
            return super.keyPressed(key);
        }

        @Override protected void appendClickableNarrations(NarrationMessageBuilder builder) { appendDefaultNarrations(builder); }

        @Override protected void renderWidget(DrawContext ctx, int mx, int my, float delta) {
            int x = getX(), y = getY();
            boolean down = pending == this;
            CinderMenuArt.action(ctx, x, y, width, height, heat, down, active);
            int cy = y + height / 2 + (down ? 1 : 0);
            boolean minor = index >= 3;
            int pad = Math.round((minor ? 8 : 12) * unit);
            float scale = minor ? unit * .83f : unit;
            int start = x + pad + Math.round((minor ? 15 : 23) * unit);
            int ink = CinderUiTokens.lerpColor(minor ? CinderMenuArt.LILAC : 0xFFE7C9FF, CinderMenuArt.EMBER, heat);
            var mat = ctx.getMatrices();
            mat.pushMatrix();
            mat.translate(x + pad, cy - 5.5f * scale);
            mat.scale(scale, scale);
            int[] rows = GLYPHS[index];
            for (int row = 0; row < rows.length; row++) {
                int bits = rows[row];
                while (bits != 0) {
                    int left = Integer.numberOfTrailingZeros(bits);
                    int span = Integer.numberOfTrailingZeros(~(bits >>> left));
                    ctx.fill(left, row, left + span, row + 1, ink);
                    bits &= -1 << (left + span);
                }
            }
            mat.popMatrix();
            CinderMenuArt.text(ctx, textRenderer, getMessage(), start, cy, x + width - start - pad - (minor ? 0 : pad),
                    minor && heat < .3f ? 0xFFDBCCDF : CinderMenuArt.PAPER, Math.max(.88f, unit), false);
            if (!minor) {
                mat.pushMatrix();
                mat.translate(x + width - pad - (6 - heat * 2) * unit, cy - 3.5f * unit);
                mat.scale(unit, unit);
                int color = CinderUiTokens.lerpColor(0xFF81618C, CinderMenuArt.PAPER, heat);
                for (int i = 0; i < 7; i++) {
                    int shift = 3 - Math.abs(3 - i);
                    ctx.fill(shift, i, shift + 2, i + 1, color);
                }
                mat.popMatrix();
            }
        }
    }
}
