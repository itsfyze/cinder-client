package dev.cinder.basefinding.parity.modules;

import dev.cinder.basefinding.parity.event.EventHandler;
import dev.cinder.basefinding.parity.event.Stage;
import dev.cinder.basefinding.parity.event.impl.TickEvent;
import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.ModuleCategory;
import dev.cinder.basefinding.parity.setting.lite.NumberSetting;
import net.minecraft.client.MinecraftClient;

public final class RenderDistanceToggle extends BusModule {
   private static final int RESTORE_AFTER_TICKS = 10;
   private static final int REARM_MARGIN = 2;
   private final NumberSetting lowDistance = this.addSetting("low-distance", new NumberSetting("Low Distance", 2.0F, 2.0F, 32.0F).step(1.0F));
   private final NumberSetting resetY = this.addSetting("reset-y", new NumberSetting("Reset Y", -1.0F, -64.0F, 320.0F).step(1.0F));
   private boolean armed = true;
   private boolean restoring;
   private int timer;
   private int savedDistance = -1;
   private int forcedDistance = -1;

   public RenderDistanceToggle() {
      super("render-distance-toggle", "Render Distance Toggle", "Reloads chunks when you go below a Y level.", ModuleCategory.BASE_RAID);
   }

   @Override
   public void onEnable() {
      this.armed = true;
      this.restoring = false;
      this.timer = 0;
      this.savedDistance = -1;
      this.forcedDistance = -1;
   }

   @Override
   public void onDisable() {
      if (this.restoring) {
         this.restore(MinecraftClient.getInstance());
      }
   }

   @EventHandler(stage = Stage.POST)
   public void onTick(TickEvent event) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null && mc.world != null) {
         int y = mc.player.getBlockY();
         if (!this.restoring && y > this.resetY.getInt() + 2) {
            this.armed = true;
         }

         if (this.armed && y <= this.resetY.getInt()) {
            this.armed = false;
            this.restoring = true;
            this.timer = 0;
            this.savedDistance = (Integer)mc.options.getViewDistance().getValue();
            this.forcedDistance = this.lowDistance.getInt();
            try {
               apply(mc, this.forcedDistance);
            } finally {
               this.forcedDistance = mc.options.getViewDistance().getValue();
            }
         } else if (this.restoring && ++this.timer >= 10) {
            this.restore(mc);
         }
      } else if (this.restoring) {
         this.restore(mc);
      }
   }

   private void restore(MinecraftClient mc) {
      // Do not overwrite a newer user-selected distance during this temporary operation.
      if (this.savedDistance >= 0 && this.forcedDistance >= 0
            && mc.options.getViewDistance().getValue() == this.forcedDistance
            && this.savedDistance != this.forcedDistance) {
         apply(mc, this.savedDistance);
      }

      this.savedDistance = -1;
      this.forcedDistance = -1;
      this.restoring = false;
   }

   private static void apply(MinecraftClient mc, int chunks) {
      mc.options.getViewDistance().setValue(chunks);
      mc.options.sendClientSettings();
   }
}
