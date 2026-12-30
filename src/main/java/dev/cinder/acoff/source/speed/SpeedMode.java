/* Source: SoberClient Free, Violet; GPL-3.0-or-later. Mapped for Cinder. */
package dev.cinder.acoff.source.speed;

import dev.cinder.acoff.source.Speed;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.player.PlayerEntity;

public abstract class SpeedMode {
   private static final double BASE_SPEED = 0.2873;
   protected final Speed settings;
   protected int stage;
   protected double distance;
   protected double speed;

   protected SpeedMode(Speed settings) {
      this.settings = settings;
      this.reset();
   }

   public void onTick(PlayerEntity player) {
   }

   public Vec3d onMove(PlayerEntity player, net.minecraft.util.PlayerInput input, Vec3d movement) {
      return movement;
   }

   public void onRubberband() {
      this.reset();
   }

   public void onActivate() {
   }

   public void onDeactivate() {
   }

   protected double getDefaultSpeed(PlayerEntity player) {
      double defaultSpeed = 0.2873;
      StatusEffectInstance speedEffect = player.getStatusEffect(StatusEffects.SPEED);
      if (speedEffect != null) {
         defaultSpeed *= 1.0 + 0.2 * (speedEffect.getAmplifier() + 1);
      }

      StatusEffectInstance slowness = player.getStatusEffect(StatusEffects.SLOWNESS);
      if (slowness != null) {
         defaultSpeed /= 1.0 + 0.2 * (slowness.getAmplifier() + 1);
      }

      return defaultSpeed;
   }

   protected void reset() {
      this.stage = 0;
      this.distance = 0.0;
      this.speed = 0.2873;
   }

   protected double getHop(PlayerEntity player, double height) {
      StatusEffectInstance jumpBoost = player.getStatusEffect(StatusEffects.JUMP_BOOST);
      if (jumpBoost != null) {
         height += (jumpBoost.getAmplifier() + 1) * 0.1F;
      }

      return height;
   }
}
