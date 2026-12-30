/* Source: SoberClient Free, Violet; GPL-3.0-or-later. Mapped for Cinder. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.module.Category;
import dev.cinder.basefinding.parity.module.Module;
import dev.cinder.basefinding.parity.setting.IntSetting;
import dev.cinder.basefinding.parity.setting.Setting;
import java.util.Locale;
import net.minecraft.entity.player.PlayerEntity;

public class Reach extends Module {
   private static volatile Reach instance;
   private final Setting<Integer> entity = this.add(new IntSetting("Entity Reach", "Extra reach for hitting players and mobs, in tenths of a block.", 5, 0, 30));
   private final Setting<Integer> block = this.add(
      new IntSetting("Block Reach", "Extra reach for breaking and placing blocks, in tenths of a block.", 5, 0, 30)
   );

   public Reach() {
      super("Reach", "Lets you hit players and reach blocks from further away.", Category.MOVEMENT);
      instance = this;
   }



   public double entityExtra() {
      return this.entity.get().intValue() / 10.0;
   }

   public double blockExtra() {
      return this.block.get().intValue() / 10.0;
   }

   public void configure(int entityExtra, int blockExtra) { entity.set(entityExtra); block.set(blockExtra); }

   @Override
   public String getInfoString() {
      return String.format(Locale.ROOT, "+%.1f", this.entity.get().intValue() / 10.0);
   }
}
