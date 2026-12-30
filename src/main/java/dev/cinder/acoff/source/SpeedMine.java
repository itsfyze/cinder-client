/* SoberClient Free/Violet GPL-3.0-or-later; supported mining settings and Damage progress branch. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.module.Category;
import dev.cinder.basefinding.parity.module.Module;
import dev.cinder.basefinding.parity.setting.BoolSetting;
import dev.cinder.basefinding.parity.setting.EnumSetting;
import dev.cinder.basefinding.parity.setting.IntSetting;
import dev.cinder.basefinding.parity.setting.Setting;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.BlockPos;

public class SpeedMine extends Module {
   private final Setting<SpeedMine.Mode> mode = this.add(
      new EnumSetting<>(
         "Mode",
         "Damage adjusts mining speed; Haste uses an actual server-owned effect in private worlds.",
         SpeedMine.Mode.Damage
      )
   );
   private final Setting<Integer> speed = this.add(new IntSetting("Speed", "How much faster you mine in percent. 100 is normal speed.", 140, 100, 300))
      .visible(() -> this.mode.get() == SpeedMine.Mode.Damage);
   private final Setting<Integer> haste = this.add(new IntSetting("Haste Level", "Level of the Haste effect.", 2, 1, 4))
      .visible(() -> this.mode.get() == SpeedMine.Mode.Haste);
   private final Setting<Boolean> noDelay = this.add(new BoolSetting("No Break Delay", "Removes the short pause before you can start on the next block.", true));
   private BlockPos lastPos;
   private float lastProgress;

   public SpeedMine() {
      super("Speed Mine", "Adjusts mining speed where permitted.", Category.MOVEMENT);
   }

   public void configure(Mode mode, int speed, int haste, boolean noDelay) {
      this.mode.set(mode);this.speed.set(speed);this.haste.set(haste);this.noDelay.set(noDelay);
   }

   public int cooldown(int original) { return this.noDelay.get() ? 0 : original; }
   public double damageFactor() { return this.speed.get().intValue() / 100.0; }
   public int hasteLevel() { return this.haste.get(); }

   public float onProgress(boolean breaking, BlockPos pos, float progress) {
      if (this.mode.get() != Mode.Damage || !breaking) {
         this.lastPos = null;
         return progress;
      }
      if (pos != null && pos.equals(this.lastPos) && progress > this.lastProgress) {
                  float boosted = progress + (progress - this.lastProgress) * (this.speed.get().intValue() / 100.0F - 1.0F);
                  
                  progress = Math.min(1.0F, boosted);
               }

      this.lastPos = pos == null ? null : pos.toImmutable();
      this.lastProgress = progress;
      return progress;
   }
   @Override public void onDisable(){ this.lastPos=null;this.lastProgress=0; }
   @Override
   public String getInfoString() {
      return switch ((SpeedMine.Mode)this.mode.get()) {
         case Damage -> this.speed.get() + "%";
         case Haste -> "Haste " + this.haste.get();
      };
   }

   public enum Mode {
      Damage("Damage"),
      Haste("Haste");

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
