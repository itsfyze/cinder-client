/* Source: SoberClient Free, Violet; GPL-3.0-or-later. Mapped for Cinder. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.ModuleCategory;
import dev.cinder.basefinding.parity.setting.lite.BooleanSetting;
import dev.cinder.basefinding.parity.setting.lite.NumberSetting;
import net.minecraft.entity.Entity;

public final class EntitySpeed extends BusModule {
   public static volatile EntitySpeed active;
   private final NumberSetting horizontalSpeed = this.addSetting("horizontal-speed", new NumberSetting("Horizontal Speed", 10.0F, 0.0F, 50.0F).step(0.5F));
   private final BooleanSetting onlyOnGround = this.addSetting("only-on-ground", new BooleanSetting("Only On Ground", false));
   private final BooleanSetting inWater = this.addSetting("in-water", new BooleanSetting("In Water", true));

   public EntitySpeed() {
      super("entity-speed", "Entity Speed", "Makes you go faster horizontally when riding entities.", ModuleCategory.MOVEMENT);
   }

   @Override
   public void onEnable() {
      // Activation owned by the Cinder authority adapter.
      // Existing Cinder movement hook owns dispatch.
   }

   @Override
   public void onDisable() {
      // Deactivation owned by the Cinder authority adapter.
      // Existing Cinder movement hook owns dispatch.
   }

   public void configure(float speed, boolean ground, boolean water) { horizontalSpeed.set(speed); onlyOnGround.set(ground); inWater.set(water); }

   public boolean appliesTo(Entity vehicle) {
      return (!this.onlyOnGround.get() || vehicle.isOnGround() || vehicle.isOnRail()) && (this.inWater.get() || !vehicle.isTouchingWater());
   }

   public double horizontalSpeed() {
      return this.horizontalSpeed.get();
   }
}
