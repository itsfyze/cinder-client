/* Adapted from SoberClient ChunkOverlay; original attribution retained in project notices. */
package dev.cinder.basefinding.render;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.Long2FloatMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.List;



import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;


public final class ChunkOverlay {
   public static final double MARKER_Y = 63.0;
   private static final float EDGE_SHADE = 0.77F;
   private static final float LINE_WIDTH = 1.5F;
   private static final double CORNER_RADIUS = 2.0;
   private static final int ARC_SEGMENTS = 4;
   private static final float GROW_SECONDS = 0.3F;
   private static final float SHRINK_SECONDS = 0.25F;
   private static final float SETTLE_SECONDS = 0.25F;
   private static final float MAX_WAIT_SECONDS = 1.0F;
   private static final float RESET_GAP_SECONDS = 0.5F;
   private final Long2FloatOpenHashMap shown = new Long2FloatOpenHashMap();
   private final LongOpenHashSet pending = new LongOpenHashSet();
   private final LongOpenHashSet done = new LongOpenHashSet();
   private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
   private final LongArrayList group = new LongArrayList();

   private long lastNanos;
   private long pendingSince;
   private long lastAdded;
   private final boolean neon;
   private final boolean square;

   public ChunkOverlay() {
      this(false);
   }

   public ChunkOverlay(boolean neon) {
      this(neon, false);
   }

   public ChunkOverlay(boolean neon, boolean square) {
      this.neon = neon;
      this.square = square;
   }

   private ChunkOverlay.Look look(int fill) {
      if (!this.neon) {
         int edge = withAlpha(Math.min(255, alpha(fill) * 3 / 2), shade(fill, 0.77F));
         return new ChunkOverlay.Look(fill, edge, 0, 0, 0, false);
      } else {
         return new ChunkOverlay.Look(
            withAlpha(Math.round(alpha(fill) * 0.55F), fill),
            withAlpha(255, whiten(fill, 0.55F)),
            withAlpha(112, whiten(fill, 0.3F)),
            withAlpha(70, whiten(fill, 0.3F)),
            withAlpha(64, whiten(fill, 0.35F)),
            true
         );
      }
   }

   private static int whiten(int color, float amount) {
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      return Math.round(r + (255 - r) * amount) << 16 | Math.round(g + (255 - g) * amount) << 8 | Math.round(b + (255 - b) * amount);
   }

   public void draw(Render3D lines, LongSet chunks, int fill) {
      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.0F : (float)(now - this.lastNanos) / 1.0E9F;
      this.lastNanos = now;
      if (dt > 0.5F) {
         this.shown.clear();
         this.pending.clear();

      }

      this.collect(chunks, now);
      this.step(chunks, dt);
      if (this.shown.isEmpty()) {

      } else {
         ChunkOverlay.Look look = this.look(fill);

         this.done.clear();
         LongIterator keys = this.shown.keySet().iterator();

         while (keys.hasNext()) {
            long start = keys.nextLong();
            if (this.done.add(start)) {
               this.drawGroup(lines, chunks, start, look);
            }
         }
      }
   }

   private void collect(LongSet chunks, long now) {
      LongIterator keys = chunks.iterator();

      while (keys.hasNext()) {
         long key = keys.nextLong();
         if (!this.shown.containsKey(key) && !this.pending.contains(key)) {
            if (this.pending.isEmpty()) {
               this.pendingSince = now;
            }

            this.pending.add(key);
            this.lastAdded = now;
         }
      }

      keys = this.pending.iterator();

      while (keys.hasNext()) {
         if (!chunks.contains(keys.nextLong())) {
            keys.remove();
         }
      }

      if (!this.pending.isEmpty() && (!((float)(now - this.lastAdded) / 1.0E9F < 0.25F) || !((float)(now - this.pendingSince) / 1.0E9F < 1.0F))) {
         keys = this.pending.iterator();

         while (keys.hasNext()) {
            this.shown.put(keys.nextLong(), 0.0F);
         }

         this.pending.clear();
      }
   }

   private void step(LongSet chunks, float dt) {
      ObjectIterator<Entry> entries = this.shown.long2FloatEntrySet().fastIterator();

      while (entries.hasNext()) {
         Entry entry = (Entry)entries.next();
         if (chunks.contains(entry.getLongKey())) {
            entry.setValue(Math.min(1.0F, entry.getFloatValue() + dt / 0.3F));
         } else {
            float left = entry.getFloatValue() - dt / 0.25F;
            if (left <= 0.0F) {
               entries.remove();
            } else {
               entry.setValue(left);
            }
         }
      }
   }

   private void drawGroup(Render3D lines, LongSet chunks, long start, ChunkOverlay.Look look) {
      float progress = this.shown.get(start);
      boolean present = chunks.contains(start);
      this.group.clear();
      this.queue.enqueue(start);
      double sumX = 0.0;
      double sumZ = 0.0;

      while (!this.queue.isEmpty()) {
         long key = this.queue.dequeueLong();
         this.group.add(key);
         int cx = ChunkPos.getPackedX(key);
         int cz = ChunkPos.getPackedZ(key);
         sumX += (cx << 4) + 8.0;
         sumZ += (cz << 4) + 8.0;
         this.visit(chunks, ChunkPos.toLong(cx, cz - 1), progress, present);
         this.visit(chunks, ChunkPos.toLong(cx, cz + 1), progress, present);
         this.visit(chunks, ChunkPos.toLong(cx - 1, cz), progress, present);
         this.visit(chunks, ChunkPos.toLong(cx + 1, cz), progress, present);
      }

      float size = easeOut(progress);
      if (!(size <= 0.001F)) {
         double mx = sumX / this.group.size();
         double mz = sumZ / this.group.size();
         ChunkOverlay.Look groupLook = size >= 1.0F ? look : look.fade(size);

         for (int i = 0; i < this.group.size(); i++) {
            long key = this.group.getLong(i);
            int cx = ChunkPos.getPackedX(key);
            int cz = ChunkPos.getPackedZ(key);
            double x0 = mx + ((cx << 4) - mx) * size;
            double z0 = mz + ((cz << 4) - mz) * size;
            double x1 = x0 + 16.0 * size;
            double z1 = z0 + 16.0 * size;
            boolean north = !this.joined(chunks, ChunkPos.toLong(cx, cz - 1), progress, present);
            boolean south = !this.joined(chunks, ChunkPos.toLong(cx, cz + 1), progress, present);
            boolean west = !this.joined(chunks, ChunkPos.toLong(cx - 1, cz), progress, present);
            boolean east = !this.joined(chunks, ChunkPos.toLong(cx + 1, cz), progress, present);
            tile(lines, x0, z0, x1, z1, this.square ? 0.0 : 2.0 * size, north, south, west, east, groupLook);
         }
      }
   }

   private void visit(LongSet chunks, long key, float progress, boolean present) {
      if (this.joined(chunks, key, progress, present) && this.done.add(key)) {
         this.queue.enqueue(key);
      }
   }

   private boolean joined(LongSet chunks, long key, float progress, boolean present) {
      return this.shown.containsKey(key) && this.shown.get(key) == progress && chunks.contains(key) == present;
   }

   private static void tile(
      Render3D lines,
      double x0,
      double z0,
      double x1,
      double z1,
      double radius,
      boolean north,
      boolean south,
      boolean west,
      boolean east,
      ChunkOverlay.Look look
   ) {
      double nw = north && west ? radius : 0.0;
      double ne = north && east ? radius : 0.0;
      double se = south && east ? radius : 0.0;
      double sw = south && west ? radius : 0.0;
      List<Vec3d> outline = new ArrayList<>(20);
      corner(outline, lines, x0 + nw, z0 + nw, nw, 180.0, look);
      corner(outline, lines, x1 - ne, z0 + ne, ne, 270.0, look);
      corner(outline, lines, x1 - se, z1 - se, se, 0.0, look);
      corner(outline, lines, x0 + sw, z1 - sw, sw, 90.0, look);
      plane(lines, outline, look.fill());
      if (north) {
         edge(lines, x0 + nw, z0, x1 - ne, z0, look);
      }

      if (south) {
         edge(lines, x0 + sw, z1, x1 - se, z1, look);
      }

      if (west) {
         edge(lines, x0, z0 + nw, x0, z1 - sw, look);
      }

      if (east) {
         edge(lines, x1, z0 + ne, x1, z1 - se, look);
      }

      grid(lines, x0, z0, x1, z1, look);
   }

   private static void corner(List<Vec3d> outline, Render3D lines, double cx, double cz, double radius, double startDegrees, ChunkOverlay.Look look) {
      if (radius <= 0.0) {
         outline.add(new Vec3d(cx, 63.0, cz));
      } else {
         Vec3d previous = null;

         for (int i = 0; i <= 4; i++) {
            double angle = Math.toRadians(startDegrees + 90.0 * i / 4.0);
            Vec3d point = new Vec3d(cx + Math.cos(angle) * radius, 63.0, cz + Math.sin(angle) * radius);
            outline.add(point);
            if (previous != null) {
               stroke(lines, previous, point, look);
            }

            previous = point;
         }
      }
   }

   private static float easeOut(float t) {
      float inv = 1.0F - t;
      return 1.0F - inv * inv * inv;
   }

   private static int fade(int color, float amount) {
      return withAlpha(Math.round(alpha(color) * amount), color);
   }

   private static void edge(Render3D lines, double ax, double az, double bx, double bz, ChunkOverlay.Look look) {
      stroke(lines, new Vec3d(ax, 63.0, az), new Vec3d(bx, 63.0, bz), look);
   }

   private static void stroke(Render3D lines, Vec3d from, Vec3d to, ChunkOverlay.Look look) {
      if (look.neon()) {
         line(lines, from, to, look.halo(), 7.0F);
         line(lines, from, to, look.glow(), 3.5F);
         line(lines, from, to, look.edge(), 1.6F);
      } else {
         line(lines, from, to, look.edge(), 1.5F);
      }
   }

   private static void grid(Render3D lines, double x0, double z0, double x1, double z1, ChunkOverlay.Look look) {
      if (look.neon() && alpha(look.grid()) != 0) {
         double insetX = (x1 - x0) * 0.025;
         double insetZ = (z1 - z0) * 0.025;

         for (int k = 1; k < 4; k++) {
            double x = x0 + (x1 - x0) * k / 4.0;
            double z = z0 + (z1 - z0) * k / 4.0;
            line(lines, new Vec3d(x, 63.0, z0 + insetZ), new Vec3d(x, 63.0, z1 - insetZ), look.grid(), 1.0F);
            line(lines, new Vec3d(x0 + insetX, 63.0, z), new Vec3d(x1 - insetX, 63.0, z), look.grid(), 1.0F);
         }
      }
   }

   private record Look(int fill, int edge, int glow, int halo, int grid, boolean neon) {
      ChunkOverlay.Look fade(float amount) {
         return new ChunkOverlay.Look(
            ChunkOverlay.fade(this.fill, amount),
            ChunkOverlay.fade(this.edge, amount),
            ChunkOverlay.fade(this.glow, amount),
            ChunkOverlay.fade(this.halo, amount),
            ChunkOverlay.fade(this.grid, amount),
            this.neon
         );
      }
   }

   private static void line(Render3D renderer, Vec3d from, Vec3d to, int color, float width) {
      renderer.setLineWidth(width);
      renderer.line(from.x, from.y, from.z, to.x, to.y, to.z, Color.fromPacked(color));
   }

   private static void plane(Render3D renderer, List<Vec3d> outline, int color) {
      if (outline.size() < 3) return;
      Vec3d first = outline.get(0);
      for (int i = 1; i + 1 < outline.size(); i++) {
         Vec3d b = outline.get(i), c = outline.get(i + 1);
         renderer.quad(first.x, first.y, first.z, b.x, b.y, b.z, c.x, c.y, c.z, c.x, c.y, c.z, Color.fromPacked(color));
      }
   }

   private static int alpha(int color) { return color >>> 24; }
   private static int withAlpha(int alpha, int color) { return (alpha << 24) | (color & 0xFFFFFF); }
   private static int shade(int color, float amount) {
      return withAlpha(alpha(color), Math.round((color >> 16 & 255) * amount) << 16
         | Math.round((color >> 8 & 255) * amount) << 8 | Math.round((color & 255) * amount));
   }

   public void clear() {
      shown.clear(); pending.clear(); done.clear(); queue.clear(); group.clear();
      lastNanos = pendingSince = lastAdded = 0;
   }
}