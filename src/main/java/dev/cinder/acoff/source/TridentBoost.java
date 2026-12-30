/* Source: SoberClient Free, Violet; GPL-3.0-or-later. Mapped for Cinder. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.ModuleCategory;
import dev.cinder.basefinding.parity.setting.lite.NumberSetting;
import dev.cinder.basefinding.parity.setting.lite.BooleanSetting;

public final class TridentBoost extends BusModule {
   public static volatile TridentBoost active;
   private final NumberSetting boost = this.addSetting("boost", new NumberSetting("Boost", 2.0F, 0.1F, 10.0F).step(0.1F));

   private final BooleanSetting outOfWater = this.addSetting("out-of-water", new BooleanSetting("Out Of Water", true));

   public TridentBoost() {
      super("trident-boost", "Trident Boost", "Boosts you when using riptide with a trident.", ModuleCategory.MOVEMENT);
   }

   @Override
   public void onEnable() {
      // Owner-scoped activation.
   }

   @Override
   public void onDisable() {
      // Owner-scoped deactivation.
   }

   public double riptideMultiplier() {
      return this.isEnabled() ? this.boost.get() : 1.0;
   }

   public void configure(float value) { this.boost.set(value); }

   // Original donor predicate, with per-side activation instead of the donor global.
   public boolean allowOutOfWater() { return this.isEnabled() && this.outOfWater.get(); }
   public void configureOutOfWater(boolean value) { this.outOfWater.set(value); }


}
