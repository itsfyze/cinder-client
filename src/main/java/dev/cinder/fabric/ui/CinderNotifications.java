package dev.cinder.fabric.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CinderNotifications {
    private static final Identifier ICON = Identifier.of("cinder", "branding/window/icon_32.png");
    private static final int WIDTH = 220;
    private static final int MAX_VISIBLE = 4;
    private static final int MAX_ENTRIES = 12;
    private static final float TRANSITION = .45f;
    private static final float DURATION = 4.5f;
    private static final List<Entry> entries = new ArrayList<>(MAX_ENTRIES);
    private static ClientWorld world;
    private static long lastFrame;
    private static int occupiedRight;
    private static int occupiedBottom;

    public enum Type {
        INFO(0), SUCCESS(0xFF4CC38A), WARNING(0xFFE8B84A), ERROR(0xFFE05555);

        final int color;

        Type(int color) { this.color = color; }
    }

    private static final class Entry {
        final String title;
        final String heading;
        final String message;
        final Type type;
        final long created;
        long started;
        int count = 1;
        float shownY = 6;
        int textWidth;
        boolean truncated;
        List<OrderedText> lines = List.of();

        Entry(String title, String message, Type type, long now) {
            this.title = title;
            this.heading = title.toUpperCase(Locale.ROOT);
            this.message = message;
            this.type = type;
            created = started = now;
        }
    }

    private CinderNotifications() {}

    public static void push(String title, String message, Type type) {
        var client = MinecraftClient.getInstance();
        var source = client.world;
        if (source == null) return;
        client.execute(() -> {
            if (client.world != source || client.currentScreen instanceof CinderOverlay) return;
            updateWorld(source);
            long now = System.nanoTime();
            entries.removeIf(entry -> age(entry, now) >= DURATION);
            for (Entry entry : entries) {
                if (entry.type == type && entry.title.equals(title) && entry.message.equals(message)
                        && age(entry, now) < DURATION - TRANSITION) {
                    entry.started = now - Math.min(now - entry.started, 450_000_000L);
                    if (entry.count < 999) entry.count++;
                    return;
                }
            }
            entries.addFirst(new Entry(title, message, type, now));
            if (entries.size() > MAX_ENTRIES) entries.removeLast();
        });
    }

    public static void updateWorld(ClientWorld current) {
        if (world == current) return;
        world = current;
        entries.clear();
        lastFrame = 0;
        occupiedRight = occupiedBottom = 0;
    }

    public static void tick(ClientWorld current, long now) {
        updateWorld(current);
        if (!entries.isEmpty()) entries.removeIf(entry -> age(entry, now) >= DURATION);
    }

    public static boolean hasEntries() { return !entries.isEmpty(); }

    /** Called by the second notification pass in scaled GUI coordinates. */
    public static int clearanceAt(float left) {
        return occupiedBottom > 0 && left < occupiedRight + 5 ? occupiedBottom + 5 : 0;
    }

    public static void draw(DrawContext context, int topClearance) {
        occupiedRight = occupiedBottom = 0;
        if (entries.isEmpty()) return;
        var client = MinecraftClient.getInstance();
        if (world != client.world) {
            updateWorld(client.world);
            return;
        }
        long now = System.nanoTime();
        float delta = lastFrame == 0 ? .05f : Math.min(.05f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        entries.removeIf(entry -> age(entry, now) >= DURATION);
        int width = Math.min(WIDTH, context.getScaledWindowWidth() - 12);
        if (width < 88) return;
        int x = (context.getScaledWindowWidth() - width) / 2;
        float y = topClearance;
        int nextTop = topClearance > 6 ? topClearance : 0;
        int shown = 0;
        var font = client.textRenderer;
        for (Entry entry : entries) {
            if (shown++ == MAX_VISIBLE) break;
            float age = age(entry, now);
            float in = 1 - cube(1 - Math.min(1, age / TRANSITION));
            float out = cube(Math.max(0, (age - DURATION + TRANSITION) / TRANSITION));
            float alpha = in * (1 - out);
            if (alpha < .025f) continue;
            if (entry.textWidth != width - 42) {
                entry.textWidth = width - 42;
                var lines = font.wrapLines(Text.literal(entry.message), Math.max(1, entry.textWidth - font.getWidth("...")));
                entry.lines = List.copyOf(lines.subList(0, Math.min(5, lines.size())));
                entry.truncated = lines.size() > entry.lines.size();
            }
            int visibleLines = Math.min(entry.lines.size(), Math.max(0, (int)(context.getScaledWindowHeight() - 6 - y - 28) / 10));
            if (visibleLines == 0 && !entry.lines.isEmpty()) break;
            int height = 28 + visibleLines * 10;
            entry.shownY += (y - entry.shownY) * (1 - (float)Math.exp(-14 * delta));
            if (now - entry.created < 50_000_000L) entry.shownY = y;
            int top = Math.max(nextTop, Math.round(entry.shownY - (1 - in) * 14 - out * 10));
            if (top + height > context.getScaledWindowHeight() - 6) break;
            entry.shownY = Math.max(entry.shownY, top);
            occupiedRight = x + width;
            occupiedBottom = top + height;
            nextTop = occupiedBottom + 5;
            int accent = entry.type == Type.INFO ? CinderTheme.readable() : entry.type.color;
            CinderGlass.card(context, x, top, width, height, 8, alpha(0x33000000, alpha), alpha(CinderTheme.BORDER, alpha), alpha(CinderTheme.PANEL, alpha));
            CinderGlass.pill(context, x + 2, top + 3, 2, height - 10, alpha(accent, alpha));
            context.drawTexture(RenderPipelines.GUI_TEXTURED, ICON, x + 8, top + (height - 20) / 2,
                    0, 0, 20, 20, 32, 32, 32, 32, alpha(0xFFFFFFFF, alpha));
            String count = entry.count > 1 ? "×" + entry.count : "";
            int headerWidth = width - 42 - (count.isEmpty() ? 0 : font.getWidth(count) + 5);
            String title = font.trimToWidth(entry.heading, Math.max(0, headerWidth));
            context.drawText(font, title, x + 33, top + 5, alpha(CinderUiTokens.lerpColor(CinderTheme.TEXT, accent, .55F), alpha), false);
            if (!count.isEmpty()) {
                context.drawText(font, count, x + width - 9 - font.getWidth(count), top + 5,
                        alpha(CinderTheme.MUTED, alpha), false);
            }
            int lineY = top + 19;
            for (int i=0;i<visibleLines;i++) {
                OrderedText line=entry.lines.get(i);
                context.drawText(font, line, x + 33, lineY, alpha(CinderTheme.TEXT, alpha), false);
                if (i == visibleLines - 1 && (entry.truncated || visibleLines < entry.lines.size()))
                    context.drawText(font, "...", x + width - 9 - font.getWidth("..."), lineY, alpha(CinderTheme.TEXT, alpha), false);
                lineY += 10;
            }
            int bar = Math.round((width - 16) * (1 - age / DURATION));
            CinderGlass.pill(context, x + 8, top + height - 5, width - 16, 2, alpha(CinderTheme.BORDER, alpha));
            if (bar > 0) CinderGlass.pill(context, x + 8, top + height - 5, bar, 2, alpha(accent, alpha));
            y += height + 5;
        }
    }

    private static float age(Entry entry, long now) { return (now - entry.started) / 1_000_000_000f; }
    private static float cube(float x) { return x * x * x; }
    private static int alpha(int color, float alpha) {
        return (Math.round((color >>> 24) * alpha) << 24) | (color & 0xFFFFFF);
    }
}
