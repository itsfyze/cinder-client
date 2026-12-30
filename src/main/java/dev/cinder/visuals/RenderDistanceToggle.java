package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;

public final class RenderDistanceToggle extends VisualModule {
   private static final int RESTORE_AFTER_TICKS = 10;
   private static final int REARM_MARGIN = 2;
   public int lowDistance = 2;
   public int resetY = -1;

   @Override public String id() { return "render_distance_toggle"; }

   private boolean armed = true;
   private boolean restoring;
   private int timer;
   private int savedDistance = -1;

   @Override
   public void clear() {
      if (this.restoring) {
         this.restore(MinecraftClient.getInstance());
      }
      this.armed = true;
      this.timer = 0;
      this.savedDistance = -1;
   }

   public void update(MinecraftClient mc) {
      if (!enabled()) return;
      if (mc.player != null && mc.world != null) {
         int y = mc.player.getBlockY();
         if (!this.restoring && y > this.resetY + REARM_MARGIN) {
            this.armed = true;
         }

         if (this.armed && y <= this.resetY) {
            this.armed = false;
            this.restoring = true;
            this.timer = 0;
            this.savedDistance = mc.options.getViewDistance().getValue();
            apply(mc, this.lowDistance);
         } else if (this.restoring && ++this.timer >= RESTORE_AFTER_TICKS) {
            this.restore(mc);
         }
      } else if (this.restoring) {
         this.restore(mc);
      }
   }

   private void restore(MinecraftClient mc) {
      if (this.savedDistance >= 0) {
         apply(mc, this.savedDistance);
      }

      this.restoring = false;
   }

   private static void apply(MinecraftClient mc, int chunks) {
      mc.options.getViewDistance().setValue(chunks);
      mc.options.sendClientSettings();
   }
}
