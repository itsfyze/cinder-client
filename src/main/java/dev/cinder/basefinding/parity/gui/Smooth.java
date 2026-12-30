package dev.cinder.basefinding.parity.gui;
import dev.cinder.basefinding.parity.compat.ParityHost;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.Window;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;
public final class Smooth {
   private static final Map<Integer, Identifier> RINGS = new HashMap<>();
   private static final Map<Integer, Identifier> DISCS = new HashMap<>();
   private static final GuiBatch BATCH = new GuiBatch();
   private Smooth() {}
   public static void register(Identifier id, NativeImage image) { ParityHost.registerTexture(id, image); }
   private static int scale(DrawContext context) {
      Matrix3x2fStack m = context.getMatrices();
      double zoom = Math.max(Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01()), Math.sqrt(m.m10() * m.m10() + m.m11() * m.m11()));
      if (!(zoom > 0.01)) {
         zoom = 1.0;
      }

      Window window = MinecraftClient.getInstance().getWindow();
      double pixels = (double)window.getFramebufferHeight() / Math.max(1, window.getScaledHeight());
      return Math.max(2, Math.min(24, (int)Math.ceil(pixels * zoom * 3.0)));
   }

   private static Identifier disc(int radius, int requested, boolean ring) {
      int scale = Math.max(1, Math.min(requested, 1024 / Math.max(1, radius * 2)));
      int key = radius * 1000 + scale * 2 + (ring ? 1 : 0);
      return (ring ? RINGS : DISCS).computeIfAbsent(key, k -> {
         int size = radius * 2 * scale;
         NativeImage image = new NativeImage(size, size, false);
         float center = size / 2.0F;
         float inner = center - scale;

         for (int x = 0; x < size; x++) {
            for (int y = 0; y < size; y++) {
               float dx = x + 0.5F - center;
               float dy = y + 0.5F - center;
               float distance = (float)Math.sqrt(dx * dx + dy * dy);
               float coverage = Math.max(0.0F, Math.min(1.0F, center - distance + 0.5F));
               if (ring) {
                  coverage = Math.min(coverage, Math.max(0.0F, Math.min(1.0F, distance - inner + 0.5F)));
               }

               image.setColorArgb(x, y, Math.round(coverage * 255.0F) << 24 | 16777215);
            }
         }

         Identifier id = Identifier.of("cinder", "dynamic/parity_" + (ring ? "ring_" : "disc_") + radius + "_" + scale);
         register(id, image);
         return id;
      });
   }

   private static void solid(GuiBatch batch, int x1, int y1, int x2, int y2) {
      batch.quad(x1, y1, x2, y2, 0.5F, 0.5F, 0.5F, 0.5F);
   }

   private static void corners(GuiBatch batch, int x, int y, int w, int h, int r, int mask) {
      if ((mask & 1) != 0) {
         batch.quad(x, y, x + r, y + r, 0.0F, 0.0F, 0.5F, 0.5F);
      }

      if ((mask & 2) != 0) {
         batch.quad(x + w - r, y, x + w, y + r, 0.5F, 0.0F, 1.0F, 0.5F);
      }

      if ((mask & 4) != 0) {
         batch.quad(x, y + h - r, x + r, y + h, 0.0F, 0.5F, 0.5F, 1.0F);
      }

      if ((mask & 8) != 0) {
         batch.quad(x + w - r, y + h - r, x + w, y + h, 0.5F, 0.5F, 1.0F, 1.0F);
      }
   }

   public static void rect(DrawContext context, int x, int y, int w, int h, int r, int color, int mask) {
      if (color >>> 24 != 0 && w > 0 && h > 0) {
         
         boolean stacked = (mask & 1) != 0 && (mask & 4) != 0 || (mask & 2) != 0 && (mask & 8) != 0;
         r = Math.max(0, Math.min(r, Math.min(w / 2, stacked ? h / 2 : h)));
         if (r != 0 && mask != 0) {
            GuiBatch batch = BATCH.reset();
            solid(batch, x + r, y, x + w - r, y + h);
            int leftTop = (mask & 1) != 0 ? y + r : y;
            int leftBottom = (mask & 4) != 0 ? y + h - r : y + h;
            int rightTop = (mask & 2) != 0 ? y + r : y;
            int rightBottom = (mask & 8) != 0 ? y + h - r : y + h;
            if (leftBottom > leftTop) {
               solid(batch, x, leftTop, x + r, leftBottom);
            }

            if (rightBottom > rightTop) {
               solid(batch, x + w - r, rightTop, x + w, rightBottom);
            }

            corners(batch, x, y, w, h, r, mask);
            batch.submitTextured(context, RenderPipelines.GUI_TEXTURED, disc(r, scale(context), false), color);
         } else {
            context.fill(x, y, x + w, y + h, color);
         }
      }
   }

   public static void circle(DrawContext context, int cx, int cy, int radius, int color) {
      rect(context, cx - radius, cy - radius, radius * 2, radius * 2, radius, color);
   }

   public static void ring(DrawContext context, int cx, int cy, int radius, int color) {
      outline(context, cx - radius, cy - radius, radius * 2, radius * 2, radius, color);
   }

   public static void rect(DrawContext context, int x, int y, int w, int h, int r, int color) {
      if (color >>> 24 != 0 && w > 0 && h > 0) {
         
         r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
         if (r == 0) {
            context.fill(x, y, x + w, y + h, color);
         } else {
            GuiBatch batch = BATCH.reset();
            solid(batch, x + r, y + r, x + w - r, y + h - r);
            edges(batch, x, y, w, h, r);
            corners(batch, x, y, w, h, r, 15);
            batch.submitTextured(context, RenderPipelines.GUI_TEXTURED, disc(r, scale(context), false), color);
         }
      }
   }

   private static void edges(GuiBatch batch, int x, int y, int w, int h, int r) {
      batch.quad(x + r, y, x + w - r, y + r, 0.5F, 0.0F, 0.5F, 0.5F);
      batch.quad(x + r, y + h - r, x + w - r, y + h, 0.5F, 0.5F, 0.5F, 1.0F);
      batch.quad(x, y + r, x + r, y + h - r, 0.0F, 0.5F, 0.5F, 0.5F);
      batch.quad(x + w - r, y + r, x + w, y + h - r, 0.5F, 0.5F, 1.0F, 0.5F);
   }

   public static void outline(DrawContext context, int x, int y, int w, int h, int r, int color) {
      if (color >>> 24 != 0 && w > 0 && h > 0) {
         
         r = Math.max(1, Math.min(r, Math.min(w, h) / 2));
         GuiBatch batch = BATCH.reset();
         edges(batch, x, y, w, h, r);
         corners(batch, x, y, w, h, r, 15);
         batch.submitTextured(context, RenderPipelines.GUI_TEXTURED, disc(r, scale(context), true), color);
      }
   }


   static float pixelsPerUnit(DrawContext context) {
      Matrix3x2fStack m = context.getMatrices();
      double zoom = Math.max(Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01()), Math.sqrt(m.m10() * m.m10() + m.m11() * m.m11()));
      if (!(zoom > 0.01)) {
         zoom = 1.0;
      }

      Window window = MinecraftClient.getInstance().getWindow();
      return (float)(zoom * window.getFramebufferHeight() / Math.max(1, window.getScaledHeight()));
   }

   private static final Map<Integer,Identifier> LENSES = new HashMap<>();
   private static final GuiQuads LINES = new GuiQuads();
   private static final Identifier CIRCLE = Identifier.of("cinder","dynamic/parity_glass_circle");
   private static final float[] CENTER_UV = {0.5F,0.5F,0.5F,0.5F,0.5F,0.5F,0.5F,0.5F};
   private static boolean created;
   private static void ensureCreated() {
      if (created) return;
      NativeImage circle = new NativeImage(128, 128, false);
      float center = 64.0F;
      for (int x=0;x<128;x++) for(int y=0;y<128;y++){
         float dx=x+0.5F-center, dy=y+0.5F-center;
         float distance=(float)Math.sqrt(dx*dx+dy*dy);
         float coverage=Math.max(0.0F,Math.min(1.0F,center-distance));
         circle.setColorArgb(x,y,Math.round(coverage*255.0F)<<24|16777215);
      }
      register(CIRCLE,circle);
      created=true;
   }
   private static Identifier lens(int radius, int requested, int kind) {
      int scale = Math.max(1, Math.min(requested, 1024 / Math.max(1, radius * 2)));
      int key = (radius * 100 + scale) * 4 + kind;
      return LENSES.computeIfAbsent(key, k -> {
         int size = radius * 2 * scale;
         NativeImage image = new NativeImage(size, size, false);
         float center = size / 2.0F;
         float line = scale;

         for (int x = 0; x < size; x++) {
            for (int y = 0; y < size; y++) {
               float dx = x + 0.5F - center;
               float dy = y + 0.5F - center;
               float distance = (float)Math.sqrt(dx * dx + dy * dy);
               float body = clamp(center - distance + 0.5F);
               float value = 0.0F;
               if (body > 0.0F) {
                  float rim = Math.min(body, clamp(distance - (center - line) + 0.5F));
                  float inner = Math.min(clamp(center - line - distance + 0.5F), clamp(distance - (center - line * 2.0F) + 0.5F));
                  float light = distance > 0.001F ? (-dx - dy) / (distance * 1.4142135F) : 0.0F;
                  float height = dy / center;
                  if (kind == 0) {
                     float edge = rim * (0.16F + 0.62F * (float)Math.pow(Math.max(0.0F, light), 2.2));
                     float second = inner * (0.04F + 0.1F * Math.max(0.0F, light));
                     float sheen = body * 0.085F * (float)Math.pow(clamp((0.3F - height) / 1.3F), 1.7);
                     value = 1.0F - (1.0F - edge) * (1.0F - second) * (1.0F - sheen);
                  } else if (kind == 1) {
                     value = rim * 0.55F * (float)Math.pow(Math.max(0.0F, -light), 2.0);
                  } else {
                     value = body * 0.11F * (float)Math.pow(clamp((height - 0.1F) / 0.9F), 2.0);
                  }
               }

               image.setColorArgb(x, y, Math.round(clamp(value) * 255.0F) << 24 | 16777215);
            }
         }

         Identifier id = Identifier.of("cinder", "dynamic/parity_lens_" + kind + "_" + radius + "_" + scale);
         register(id, image);
         return id;
      });
   }

   private static float clamp(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   private static void lens(DrawContext context, int x, int y, int w, int h, int kind, int color) {
      if (color >>> 24 != 0) {
         int radius = Math.max(1, Math.min(w, h) / 2);
         GuiBatch batch = BATCH.reset();
         if (w >= h) {
            batch.quad(x, y, x + radius, y + h, 0.0F, 0.0F, 0.5F, 1.0F);
            batch.quad(x + radius, y, x + w - radius, y + h, 0.5F, 0.0F, 0.5F, 1.0F);
            batch.quad(x + w - radius, y, x + w, y + h, 0.5F, 0.0F, 1.0F, 1.0F);
         } else {
            batch.quad(x, y, x + w, y + radius, 0.0F, 0.0F, 1.0F, 0.5F);
            batch.quad(x, y + radius, x + w, y + h - radius, 0.0F, 0.5F, 1.0F, 0.5F);
            batch.quad(x, y + h - radius, x + w, y + h, 0.0F, 0.5F, 1.0F, 1.0F);
         }

         batch.submitTextured(context, RenderPipelines.GUI_TEXTURED, lens(radius, scale(context), kind), color);
      }
   }

   private static float bend(int w, int h) {
      return Math.max(2.0F, Math.min(13.0F, Math.min(w, h) * 0.13F));
   }

   private static void liquidRound(DrawContext context, int x, int y, int w, int h, int r, float opacity, boolean blurred) {
      Backdrop.draw(context, x, y, w, h, r, opacity, bend(w, h));
      rect(context, x, y, w, h, r, alphaOf((blurred ? 1543503872 : 1677721600) | Theme.glassTint(), opacity));
      rect(context, x, y, w, h, r, alphaOf(150994943, opacity));
      lens(context, x, y, w, h, 2, alphaOf(-16777216, opacity));
      lens(context, x, y, w, h, 0, alphaOf(-1, opacity));
      lens(context, x, y, w, h, 1, alphaOf(0xFF000000 | Theme.glassRim(), opacity));
   }

   public static void liquid(DrawContext context, int x, int y, int w, int h, int r, float opacity, boolean blurred) {
      liquid(context, x, y, w, h, r, opacity, blurred, true);
   }

   public static void liquid(DrawContext context, int x, int y, int w, int h, int r, float opacity, boolean blurred, boolean shine) {
      if (w > 0 && h > 0 && !(opacity <= 0.01F)) {
         r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
         liquidBody(context, x, y, w, h, r, opacity, blurred);
         if (shine && Theme.shimmer()) {
            shimmer(context, x, y, w, h, opacity);
         }
      }
   }

   public static void shimmer(DrawContext context, int x, int y, int w, int h, float opacity) {
      if (w > 6 && h > 6 && !(opacity <= 0.01F)) {
         double seconds = System.nanoTime() / 1.0E9;
         float cycle = 4.6F;
         float run = 1.5F;
         float t = (float)((seconds + x * 0.003 + y * 0.0015) % cycle);
         if (!(t > run)) {
            float p = t / run;
            float eased = p * p * (3.0F - 2.0F * p);
            float slant = h * 0.6F;
            float travel = w + slant * 2.0F + 24.0F;
            float cx = x - slant - 12.0F + travel * eased;
            float strength = opacity * (float)Math.sin(p * Math.PI);
            int soft = alphaOf(587202559, strength);
            int line = alphaOf(1191182335, strength);
            float band = Math.max(6.0F, Math.min(h * 0.5F, 22.0F));
            context.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
            polyline(
               context,
               new float[]{cx - slant / 2.0F, cx + slant / 2.0F},
               new float[]{y + h + 2.0F, y - 2.0F},
               new float[]{band, band},
               new int[]{soft, soft},
               2
            );
            polyline(
               context,
               new float[]{cx - slant / 2.0F + band * 0.7F, cx + slant / 2.0F + band * 0.7F},
               new float[]{y + h + 2.0F, y - 2.0F},
               new float[]{1.4F, 1.4F},
               new int[]{line, line},
               2
            );
            context.disableScissor();
         }
      }
   }

   private static void liquidBody(DrawContext context, int x, int y, int w, int h, int r, float opacity, boolean blurred) {
      if (!Backdrop.glass(context, x, y, w, h, r, opacity, bend(w, h), Theme.glassTint())) {
         if (r > 2 && r * 2 >= Math.min(w, h) - 1) {
            liquidRound(context, x, y, w, h, r, opacity, blurred);
         } else {
            float bend = bend(w, h);
            Backdrop.draw(context, x, y, w, h, r, opacity, bend);
            rect(context, x, y, w, h, r, alphaOf((blurred ? 1543503872 : 1677721600) | Theme.glassTint(), opacity));
            rect(context, x, y, w, h, r, alphaOf(117440511, opacity));
            sheen(context, x, y, w, h, r, alphaOf(251658239, opacity));
            int depth = Math.max(2, h * 2 / 5);
            int inset = Math.max(1, r / 2);
            if (h > r * 2 + 2 && w > inset * 2) {
               context.fillGradient(x + inset, y + h - depth, x + w - inset, y + h - Math.max(1, r / 2), alphaOf(0, opacity), alphaOf(369098752, opacity));
            }

            int glowSteps = Math.max(1, Math.round(bend / 2.5F));

            for (int i = 0; i < glowSteps; i++) {
               int step = 3 + i * 2;
               if (w <= step * 2 + 2 || h <= step * 2 + 2) {
                  break;
               }

               float fall = 1.0F - (float)i / glowSteps;
               outline(
                  context,
                  x + step,
                  y + step,
                  w - step * 2,
                  h - step * 2,
                  Math.max(1, r - step),
                  alphaOf(Math.round(12.0F * fall * fall) << 24 | 16777215, opacity)
               );
            }

            outline(context, x, y, w, h, r, alphaOf(1090519039, opacity));
            if (w > 4 && h > 4) {
               outline(context, x + 1, y + 1, w - 2, h - 2, Math.max(1, r - 1), alphaOf(704643072, opacity));
            }

            if (w > 6 && h > 6) {
               outline(context, x + 2, y + 2, w - 4, h - 4, Math.max(1, r - 2), alphaOf(352321535, opacity));
            }

            int bright = alphaOf(-1090519041, opacity);
            int soft = alphaOf(2046820352 | Theme.glassRim(), opacity);
            int clear = alphaOf(16777215, opacity);
            arcs(context, x, y, w, h, r, bright, 1);
            arcs(context, x, y, w, h, r, soft, 8);
            int span = w - r * 2;
            int rise = h - r * 2;
            if (span > 2) {
               horizontalGradient(context, x + r, y, x + w - r, y + 1, bright, clear);
               horizontalGradient(context, x + r, y + h - 1, x + w - r, y + h, clear, soft);
            }

            if (span > 8 && h > 6) {
               int middle = x + r + span / 2;
               int line = alphaOf(788529151, opacity);
               horizontalGradient(context, x + r, y + 1, middle, y + 2, clear, line);
               horizontalGradient(context, middle, y + 1, x + w - r, y + 2, line, clear);
            }

            if (rise > 2) {
               context.fillGradient(x, y + r, x + 1, y + h - r, bright, clear);
               context.fillGradient(x + w - 1, y + r, x + w, y + h - r, clear, soft);
            }
         }
      }
   }

   private static void arcs(DrawContext context, int x, int y, int w, int h, int r, int color, int mask) {
      if (color >>> 24 != 0 && w > 0 && h > 0) {
         ensureCreated();
         r = Math.max(1, Math.min(r, Math.min(w, h) / 2));
         GuiBatch batch = BATCH.reset();
         corners(batch, x, y, w, h, r, mask);
         batch.submitTextured(context, RenderPipelines.GUI_TEXTURED, disc(r, scale(context), true), color);
      }
   }

   public static void sheen(DrawContext context, int x, int y, int w, int h, int r, int color) {
      if (color >>> 24 != 0 && w > 0 && h > 0) {
         int top = Math.max(1, r);
         rect(context, x, y, w, top, top, color, 3);
         int depth = Math.min(h - r, Math.max(top + 2, h * 3 / 5));
         if (depth > top) {
            context.fillGradient(x, y + top, x + w, y + depth, color, color & 16777215);
         }
      }
   }

   private static int alphaOf(int color, float opacity) {
      int a = Math.round((color >>> 24) * Math.max(0.0F, Math.min(1.0F, opacity)));
      return a << 24 | color & 16777215;
   }

   public static void polygon(DrawContext context, float[] corners, int color) {
      if (color >>> 24 != 0) {
         polygon(context, corners, new int[]{color, color, color, color});
      }
   }

   public static void polygon(DrawContext context, float[] corners, int[] colors) {
      if (corners.length >= 8 && colors.length >= 4) {
         ensureCreated();
         GuiQuads quads = LINES.reset();
         quads.quad(corners, CENTER_UV, colors);
         quads.submit(context, RenderPipelines.GUI_TEXTURED, CIRCLE);
      }
   }

   public static void polyline(DrawContext context, float[] xs, float[] ys, float[] widths, int[] colors, int count) {
      if (count >= 2) {
         ensureCreated();
         float feather = 1.1F / Math.max(0.5F, pixelsPerUnit(context));
         GuiQuads quads = LINES.reset();

         for (int i = 0; i + 1 < count; i++) {
            float x0 = xs[i];
            float y0 = ys[i];
            float x1 = xs[i + 1];
            float y1 = ys[i + 1];
            float dx = x1 - x0;
            float dy = y1 - y0;
            float length = (float)Math.sqrt(dx * dx + dy * dy);
            if (!(length < 1.0E-4F)) {
               float nx = -dy / length;
               float ny = dx / length;
               float h0 = widths[i] / 2.0F;
               float h1 = widths[i + 1] / 2.0F;
               int c0 = colors[i];
               int c1 = colors[i + 1];
               int t0 = c0 & 16777215;
               int t1 = c1 & 16777215;
               if (c0 >>> 24 != 0 || c1 >>> 24 != 0) {
                  quads.quad(
                     new float[]{x0 + nx * h0, y0 + ny * h0, x1 + nx * h1, y1 + ny * h1, x1 - nx * h1, y1 - ny * h1, x0 - nx * h0, y0 - ny * h0},
                     CENTER_UV,
                     new int[]{c0, c1, c1, c0}
                  );
                  float o0 = h0 + feather;
                  float o1 = h1 + feather;
                  quads.quad(
                     new float[]{x0 + nx * o0, y0 + ny * o0, x1 + nx * o1, y1 + ny * o1, x1 + nx * h1, y1 + ny * h1, x0 + nx * h0, y0 + ny * h0},
                     CENTER_UV,
                     new int[]{t0, t1, c1, c0}
                  );
                  quads.quad(
                     new float[]{x0 - nx * h0, y0 - ny * h0, x1 - nx * h1, y1 - ny * h1, x1 - nx * o1, y1 - ny * o1, x0 - nx * o0, y0 - ny * o0},
                     CENTER_UV,
                     new int[]{c0, c1, t1, t0}
                  );
               }
            }
         }

         quads.submit(context, RenderPipelines.GUI_TEXTURED, CIRCLE);
      }
   }

   public static void horizontalGradient(DrawContext context, int x1, int y1, int x2, int y2, int left, int right) {
      if (x2 > x1 && y2 > y1) {
         Matrix3x2fStack matrices = context.getMatrices();
         matrices.pushMatrix();
         matrices.translate(x1, y2);
         matrices.rotate((float) (-Math.PI / 2));
         context.fillGradient(0, 0, y2 - y1, x2 - x1, left, right);
         matrices.popMatrix();
      }
   }

}