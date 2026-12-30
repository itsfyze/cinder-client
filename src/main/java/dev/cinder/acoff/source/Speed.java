/* Source: SoberClient Free, Violet; GPL-3.0-or-later. Mapped for Cinder. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.event.Stage;
import dev.cinder.basefinding.parity.event.impl.TickEvent;
import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.ModuleCategory;
import dev.cinder.acoff.source.speed.SpeedMode;
import dev.cinder.acoff.source.speed.StrafeSpeedMode;
import dev.cinder.acoff.source.speed.VanillaSpeedMode;
import dev.cinder.basefinding.parity.setting.lite.BooleanSetting;
import dev.cinder.basefinding.parity.setting.lite.ModeSetting;
import dev.cinder.basefinding.parity.setting.lite.NumberSetting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.player.PlayerEntity;

public final class Speed extends BusModule {
   public static volatile Speed active;
   private final ModeSetting mode = this.addSetting("mode", new ModeSetting("Mode", "Vanilla", "Strafe", "Vanilla"));
   private final NumberSetting vanillaSpeed = this.addSetting("vanilla-speed", new NumberSetting("Vanilla Speed", 5.6F, 0.0F, 20.0F).step(0.1F));
   private final NumberSetting strafeSpeed = this.addSetting("strafe-speed", new NumberSetting("Strafe Speed", 1.6F, 0.0F, 3.0F).step(0.1F));
   private final BooleanSetting inLiquids = this.addSetting("in-liquids", new BooleanSetting("In Liquids", false));
   private final BooleanSetting whenSneaking = this.addSetting("when-sneaking", new BooleanSetting("When Sneaking", false));
   private final BooleanSetting onlyOnGround = this.addSetting("only-on-ground", new BooleanSetting("Only On Ground", false));
   private SpeedMode currentMode;

   public Speed() {
      super("speed", "Speed", "Modifies your movement speed when moving on the ground.", ModuleCategory.MOVEMENT);
      this.vanillaSpeed.visibleWhen(() -> this.mode.is("Vanilla"));
      this.strafeSpeed.visibleWhen(() -> this.mode.is("Strafe"));
      this.onlyOnGround.visibleWhen(() -> this.mode.is("Vanilla"));
      this.mode.onChange(() -> this.currentMode = this.createMode());
      this.currentMode = this.createMode();
   }

   @Override
   public void onEnable() {
      this.currentMode = this.createMode();
      this.currentMode.onActivate();
   }

   @Override
   public void onDisable() {
      this.currentMode.onDeactivate();
   }

   private SpeedMode createMode() {
      return this.mode.is("Strafe") ? new StrafeSpeedMode(this) : new VanillaSpeedMode(this);
   }

   public void onPreTick(PlayerEntity player) {
      if (player != null && !this.stopSpeed(player)) this.currentMode.onTick(player);
   }



   public Vec3d onSelfMove(PlayerEntity player, net.minecraft.util.PlayerInput input, Vec3d movement) {
      if (!this.stopSpeed(player)) {
         Vec3d result = this.currentMode.onMove(player, input, movement);
         if (result != movement && movement == player.getVelocity()) {
            player.setVelocity(result);
         }

         return result;
      } else {
         return movement;
      }
   }

   private boolean stopSpeed(PlayerEntity player) {
      if (player.isGliding() || player.isClimbing() || player.getVehicle() != null) {
         return true;
      } else if (!this.whenSneaking.get() && player.isSneaking()) {
         return true;
      } else {
         return this.onlyOnGround.get() && !player.isOnGround() && this.mode.is("Vanilla")
            ? true
            : !this.inLiquids.get() && (player.isTouchingWater() || player.isInLava());
      }
   }

   public static boolean isMoving(PlayerEntity player) {
      return player.sidewaysSpeed != 0.0F || player.forwardSpeed != 0.0F;
   }

   public void configure(String mode,float vanilla,float strafe,boolean liquids,boolean sneaking,boolean ground) {
      this.mode.set(mode);this.vanillaSpeed.set(vanilla);this.strafeSpeed.set(strafe);
      this.inLiquids.set(liquids);this.whenSneaking.set(sneaking);this.onlyOnGround.set(ground);
   }

   public double vanillaSpeed() {
      return this.vanillaSpeed.get();
   }

   public double strafeSpeed() {
      return this.strafeSpeed.get();
   }


}
