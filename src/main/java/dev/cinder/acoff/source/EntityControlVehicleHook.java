/* SoberClient Free, Violet, GPL-3.0-or-later: original horizontalVelocity method. */
package dev.cinder.acoff.source;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;
public final class EntityControlVehicleHook {
   private static final double DIAGONAL = 1.0 / Math.sqrt(2.0);
   private EntityControlVehicleHook() {}
   public static Vec3d horizontalVelocity(PlayerEntity player,PlayerInput input,double bps) {
      float yaw = player.getYaw();
      Vec3d forward = Vec3d.fromPolar(0.0F, yaw);
      Vec3d right = Vec3d.fromPolar(0.0F, yaw + 90.0F);
      
      double velX = 0.0;
      double velZ = 0.0;
      boolean longitudinal = false;
      if (input.forward()) {
         velX += forward.x / 20.0 * bps;
         velZ += forward.z / 20.0 * bps;
         longitudinal = true;
      }

      if (input.backward()) {
         velX -= forward.x / 20.0 * bps;
         velZ -= forward.z / 20.0 * bps;
         longitudinal = true;
      }

      boolean lateral = false;
      if (input.right()) {
         velX += right.x / 20.0 * bps;
         velZ += right.z / 20.0 * bps;
         lateral = true;
      }

      if (input.left()) {
         velX -= right.x / 20.0 * bps;
         velZ -= right.z / 20.0 * bps;
         lateral = true;
      }

      if (longitudinal && lateral) {
         velX *= DIAGONAL;
         velZ *= DIAGONAL;
      }

      return new Vec3d(velX, 0.0, velZ);
   }
}
