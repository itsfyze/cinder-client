/* Source: SoberClient Free, Violet; GPL-3.0-or-later. Mapped for Cinder. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.event.Stage;
import dev.cinder.basefinding.parity.event.impl.TickEvent;
import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.ModuleCategory;
import dev.cinder.basefinding.parity.setting.lite.NumberSetting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.player.PlayerEntity;

public final class Spider extends BusModule {
   private static final double CLIMB_VELOCITY_THRESHOLD = 0.2;
   private final NumberSetting climbSpeed = this.addSetting("climb-speed", new NumberSetting("Climb Speed", 0.2F, 0.0F, 10.0F).step(0.1F));

   public void configure(float speed) { climbSpeed.set(speed); }

   public Spider() {
      super("spider", "Spider", "Allows you to climb walls like a spider.", ModuleCategory.MOVEMENT);
   }

   @Override
   public void onEnable() { /* Cinder dispatches authorized ticks on each owning side. */ }

   public void onPostTick(PlayerEntity player, boolean touchingWall) {
      if (player != null && touchingWall) {
         Vec3d velocity = player.getVelocity();
         if (!(velocity.y >= 0.2)) {
            player.setVelocity(velocity.x, this.climbSpeed.get(), velocity.z);
         }
      }
   }
}
