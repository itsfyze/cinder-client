/* Source: SoberClient Free, Violet; GPL-3.0-or-later. Mapped for Cinder. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.module.Category;
import dev.cinder.basefinding.parity.module.Module;
import dev.cinder.basefinding.parity.setting.EnumSetting;
import dev.cinder.basefinding.parity.setting.Setting;
import net.minecraft.item.Items;

public class FastUse extends Module {
   private final Setting<FastUse.Mode> mode = this.add(
      new EnumSetting<>(
         "Mode", "All places and throws every item as fast as possible. Xp Bottles only speeds up throwing experience bottles.", FastUse.Mode.All
      )
   );

   public FastUse() {
      super("Fast Use", "Removes the delay between placing blocks and throwing items while you hold right click.", Category.COMBAT);
   }

   public int onTick(net.minecraft.entity.player.PlayerEntity player, int cooldown) {
      if (player != null) {
         if (cooldown > 0
            && (
               this.mode.get() != FastUse.Mode.XpBottles
                  || player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE)
                  || player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE)
            )) {
            return 0;
         }
      }
      return cooldown;
   }

   public void configure(Mode value) { mode.set(value); }

   @Override
   public String getInfoString() {
      return this.mode.get().toString();
   }

   public enum Mode {
      All("All"),
      XpBottles("Xp Bottles");

      private final String title;

      Mode(String title) {
         this.title = title;
      }

      @Override
      public String toString() {
         return this.title;
      }
   }
}
