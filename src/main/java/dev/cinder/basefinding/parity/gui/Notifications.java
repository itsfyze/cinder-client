package dev.cinder.basefinding.parity.gui;



import java.util.ArrayList;
import dev.cinder.fabric.ui.CinderOverlay;
import dev.cinder.fabric.ui.CinderNotifications;
import net.minecraft.client.world.ClientWorld;
import java.util.List;
import dev.cinder.fabric.ui.CinderTheme;
import dev.cinder.fabric.ui.CinderUiTokens;
import java.util.Locale;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import dev.cinder.fabric.ui.CinderGlass;

public final class Notifications {
   private static final int WIDTH = 220;
   private static final int MAX_VISIBLE = 4;
   private static final float ENTER = 0.45F;
   private static final float EXIT = 0.45F;
   private static final List<Notifications.Entry> ENTRIES = new ArrayList<>();
   private static long lastSound;
   private static long lastFrame = System.nanoTime();

   private static ClientWorld world;

   private Notifications() {}

   public static boolean hasEntries() { return !ENTRIES.isEmpty(); }

   public static void updateWorld(ClientWorld next) {
      if (world == next) return;
      world = next;
      ENTRIES.clear();
      lastFrame = System.nanoTime();
      lastSound = 0;
   }

   public static void tick(ClientWorld current, long now) {
      updateWorld(current);
      if (!ENTRIES.isEmpty()) ENTRIES.removeIf(entry -> entry.age(now) >= entry.duration);
   }

   public static void push(String title, String message, Notifications.Type type) {
      MinecraftClient mc = MinecraftClient.getInstance();
      var source = mc.world;
      if (source == null) return;
      mc.execute(() -> {
         if (mc.world != source || mc.currentScreen instanceof CinderOverlay) return;
         long now = System.nanoTime();
         tick(source, now);
         float duration = ParityNotificationHud.duration();

         for (Notifications.Entry entry : ENTRIES) {
            if (entry.type == type && entry.title.equals(title) && entry.message.equals(message) && entry.age(now) < entry.duration - EXIT) {
               entry.started = now - Math.min(now - entry.started, 450_000_000L);
               if (entry.count < 999) entry.count++;
               return;
            }
         }

         ENTRIES.add(0, new Notifications.Entry(title, message, type, duration, now));
         if (ENTRIES.size() > 12) {
            ENTRIES.remove(ENTRIES.size() - 1);
         }

         boolean quiet = lastSound != 0 && now - lastSound < 350_000_000L;
         if (ParityNotificationHud.sound() && mc.getSoundManager() != null && !quiet) {
            lastSound = now;
            
            float volume = ParityNotificationHud.volume() / 100.0F * 0.6F;

            float shift = switch (type) {
               case INFO, SUCCESS -> 1.0F;
               case WARNING -> 0.9F;
               case ERROR -> 0.8F;
            };
            mc.getSoundManager().play(PositionedSoundInstance.master(net.minecraft.sound.SoundEvents.BLOCK_BUBBLE_COLUMN_BUBBLE_POP, 1.2F * shift, volume));
         }
      });
   }

       private static String fitTitle(String text, float width) {
       if (ParityNotificationHud.labelWidth(text) <= width) return text;
       String suffix = "...";
       if (ParityNotificationHud.labelWidth(suffix) > width) return "";
       int end = text.length();
       while (end > 0) {
          end = text.offsetByCodePoints(end, -1);
          String candidate = text.substring(0, end) + suffix;
          if (ParityNotificationHud.labelWidth(candidate) <= width) return candidate;
       }
       return suffix;
    }

    private static float easeOutCubic(float t) {
      float f = 1.0F - t;
      return 1.0F - f * f * f;
   }

   private static float easeInCubic(float t) {
      return t * t * t;
   }

   private static int withAlpha(int color, float alpha) {
      int a = Math.round((color >>> 24) * Math.max(0.0F, Math.min(1.0F, alpha)));
      return a << 24 | color & 16777215;
   }

   public static void render(DrawContext context) {
      render(context, false);
   }

   public static void render(DrawContext context, boolean bottomRight) {
      long now = System.nanoTime();
      tick(MinecraftClient.getInstance().world, now);
      float delta = Math.min(0.05F, (float)(now - lastFrame) / 1.0E9F);
      lastFrame = now;
      if (!ENTRIES.isEmpty()) { Backdrop.capture(MinecraftClient.getInstance());
         MinecraftClient mc = MinecraftClient.getInstance();
         TextRenderer font = mc.textRenderer;
         float scale = ParityNotificationHud.uiScale(context);
         int screenWidth = Math.round(context.getScaledWindowWidth() / scale);
         int screenHeight = Math.round(context.getScaledWindowHeight() / scale);
         context.getMatrices().pushMatrix();
         try {
         context.getMatrices().scale(scale, scale);
         float y = bottomRight ? 6.0F : ParityNotificationHud.topClearance((screenWidth - 220) / 2, (screenWidth + 220) / 2);
         float reserved = bottomRight
               ? CinderNotifications.clearanceAt((screenWidth - WIDTH - 6) * scale) / scale : 0;
         float limit = screenHeight - Math.max(6, reserved);
         float nextInset = y > 6 ? y : 0;
         int shown = 0;
         for (Entry entry : ENTRIES) {
            if (shown++ >= MAX_VISIBLE) break;
            float age = entry.age(now);
            float in = easeOutCubic(Math.min(1.0F, age / ENTER));
            float out = easeInCubic(Math.max(0.0F, (age - (entry.duration - EXIT)) / EXIT));
               float visible = in * (1.0F - out);
               if (visible < .025F) continue;
                if (entry.lines == null || entry.font != font) {
                   entry.lines = font.wrapLines(Theme.text(entry.message), WIDTH - 42 - font.getWidth("..."));
                   entry.font = font;
                }
                List<OrderedText> lines = entry.lines;
                int available = Math.max(0, (int)(limit - y - 28) / 10);
                int shownLines = Math.min(lines.size(), Math.min(5, available));
                if (screenWidth < 226 || shownLines == 0 && !lines.isEmpty() || limit - y < 28) break;
                boolean truncated = shownLines < lines.size();
                lines = lines.subList(0, shownLines);

                int height = 28 + lines.size() * 10;
               entry.shownY = entry.shownY + (y - entry.shownY) * (1.0F - (float)Math.exp(-14.0F * delta));
               if (age < 0.05F) {
                  entry.shownY = y;
               }

               int x = bottomRight ? screenWidth - 220 - 6 : (screenWidth - 220) / 2;
               float inset = Math.max(nextInset, entry.shownY - (1.0F - in) * 14.0F - out * 10.0F);
               if (inset + height > limit) break;
               entry.shownY = Math.max(entry.shownY, inset);
               nextInset = inset + height + 5;
               float top = bottomRight ? screenHeight - inset - height : inset;
               context.getMatrices().pushMatrix();
               try {
               context.getMatrices().translate(0.0F, top);
               int iy = 0;
               int barColor = entry.type == Notifications.Type.INFO ? CinderTheme.readable() : entry.type.color;
               CinderGlass.card(context, x, iy, 220, height, 8, withAlpha(855638016, visible), withAlpha(-13750733, visible), withAlpha(HudPalette.card(), visible * ParityNotificationHud.panelOpacity() / 100.0F));
               CinderGlass.pill(context, x + 2, iy + 4, 2, height - 11, withAlpha(0xFF000000 | barColor, visible));

               float logoHeight = Math.min(height - 10.0F, 21.0F / ParityNotificationHud.logoWidth(1.0F));
               ParityNotificationHud.logo(
                  context, x + 17.0F - ParityNotificationHud.logoWidth(logoHeight) / 2.0F, iy + (height - logoHeight) / 2.0F, logoHeight, withAlpha(-1, visible)
               );
                               String count = entry.count > 1 ? "x" + entry.count : "";
                float countWidth = count.isEmpty() ? 0 : ParityNotificationHud.labelWidth(count) + 4;
                String title = fitTitle(entry.heading, 220 - 33 - 9 - countWidth);
                ParityNotificationHud.label(context, title, x + 33, iy + 5.6F, withAlpha(CinderUiTokens.lerpColor(CinderTheme.TEXT, 0xFF000000 | barColor, .55F), visible));
                if (!count.isEmpty()) {
                   ParityNotificationHud.label(context, count, x + 220 - 9 - ParityNotificationHud.labelWidth(count), iy + 5.6F, withAlpha(-5329226, visible));
                }

               int ly = iy + 19;

                for (int i=0; i<lines.size(); i++) {
                   context.drawText(font, lines.get(i), x + 33, ly, withAlpha(-723723, visible), false);
                   if (i == lines.size()-1 && truncated)
                      context.drawText(font, "...", x + 220 - 9 - font.getWidth("..."), ly, withAlpha(-723723, visible), false);
                   ly += 10;
                }

               float remaining = 1.0F - Math.min(1.0F, age / entry.duration);
               int barWidth = Math.round(204.0F * remaining);
               CinderGlass.pill(context, x + 8, iy + height - 5, 204, 2, withAlpha(653587701, visible));
               if (barWidth > 0) {
                  CinderGlass.pill(context, x + 8, iy + height - 5, barWidth, 2, withAlpha(0xFF000000 | barColor, visible));
               }

               } finally {
                  context.getMatrices().popMatrix();
               }
               y += height + 5;
         }
         } finally {
            context.getMatrices().popMatrix();
         }
      }
   }

   private static final class Entry {
      final String title;
      final String heading;
      final String message;
      final Notifications.Type type;
      final float duration;
      long started;
      TextRenderer font;
      List<OrderedText> lines;

      float age(long now) { return (now - started) / 1_000_000_000F; }
      float shownY = 6.0F;
      int count = 1;

      Entry(String title, String message, Notifications.Type type, float duration, long started) {
         this.started = started;
         this.title = title;
         this.heading = title.toUpperCase(Locale.ROOT);
         this.message = message;
         this.type = type;
         this.duration = duration;
      }
   }

   public enum Type {
      INFO(0),
      SUCCESS(-11746422),
      WARNING(-1525686),
      ERROR(-2075307);

      final int color;

      Type(int color) {
         this.color = color;
      }
   }
}
