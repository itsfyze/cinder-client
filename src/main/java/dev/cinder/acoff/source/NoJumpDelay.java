/* Source: SoberClient Free, Violet; GPL-3.0-or-later. Mapped for Cinder. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.ModuleCategory;
import dev.cinder.basefinding.parity.setting.lite.NumberSetting;
import java.util.concurrent.ThreadLocalRandom;

public final class NoJumpDelay extends BusModule {
   public static volatile NoJumpDelay active;
   private final NumberSetting cooldown = this.addSetting("cooldown", new NumberSetting("Cooldown", 0.0F, 0.0F, 9.0F).step(1.0F));
   private final NumberSetting variance = this.addSetting("variance", new NumberSetting("Variance", 0.0F, 0.0F, 4.0F).step(1.0F));

   public NoJumpDelay() {
      super("no-jump-delay", "No Jump Delay", "Removes the delay between jumps.", ModuleCategory.MOVEMENT);
   }

   @Override
   public void onEnable() {
      // Activation owned by the Cinder authority adapter.
   }

   @Override
   public void onDisable() {
      // Deactivation owned by the Cinder authority adapter.
   }

   public void configure(int cooldown, int variance) { this.cooldown.set(cooldown); this.variance.set(variance); }

   public int rearm(int vanillaTicks) {
      int ticks = this.cooldown.getInt();
      int spread = this.variance.getInt();
      if (spread > 0) {
         ticks += ThreadLocalRandom.current().nextInt(spread + 1);
      }

      return Math.min(vanillaTicks, ticks);
   }
}
