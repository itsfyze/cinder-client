/* Source: SoberClient Free, Violet; GPL-3.0-or-later. Mapped for Cinder. */
package dev.cinder.acoff.source.speed;

import dev.cinder.acoff.source.Speed;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.player.PlayerEntity;

public final class StrafeSpeedMode extends SpeedMode {

   public StrafeSpeedMode(Speed settings) {
      super(settings);
   }

   @Override
   public Vec3d onMove(PlayerEntity player, net.minecraft.util.PlayerInput input, Vec3d movement) {
      boolean moving = Speed.isMoving(player);
      double y = movement.y;
      switch (this.stage) {
         case 0:
            if (moving) {
               this.stage++;
               this.speed = 1.18F * this.getDefaultSpeed(player) - 0.01;
            }
         case 1:
            if (moving && player.isOnGround()) {
               y = this.getHop(player, 0.40123128);
               this.speed = this.speed * this.settings.strafeSpeed();
               this.stage++;
            }
            break;
         case 2:
            this.speed = this.distance - 0.76 * (this.distance - this.getDefaultSpeed(player));
            this.stage++;
            break;
         case 3:
            if (!player.getEntityWorld().isSpaceEmpty(player.getBoundingBox().offset(0.0, player.getVelocity().y, 0.0))
               || player.verticalCollision && this.stage > 0) {
               this.stage = 0;
            }

            this.speed = this.distance - this.distance / 159.0;
      }

      this.speed = Math.max(this.speed, this.getDefaultSpeed(player));
      double[] change = transformStrafe(player, input, this.speed);
      return new Vec3d(change[0], y, change[1]);
   }

   private static double[] transformStrafe(PlayerEntity player, net.minecraft.util.PlayerInput input, double speed) {
      float forward = (input.forward() ? 1F : 0F) - (input.backward() ? 1F : 0F);
      float side = (input.left() ? 1F : 0F) - (input.right() ? 1F : 0F);
      float yaw = player.getYaw();
      if (forward == 0.0F && side == 0.0F) {
         return new double[2];
      }

      float strafe = 90.0F * side;
      if (forward != 0.0F) {
         strafe *= forward * 0.5F;
      }

      yaw -= strafe;
      if (forward < 0.0F) {
         yaw -= 180.0F;
      }

      double yawRadians = Math.toRadians(yaw);
      return new double[]{-Math.sin(yawRadians) * speed, Math.cos(yawRadians) * speed};
   }

   @Override
   public void onTick(PlayerEntity player) {
      double dx = player.getX() - player.lastX;
      double dz = player.getZ() - player.lastZ;
      this.distance = Math.sqrt(dx * dx + dz * dz);
   }
}
