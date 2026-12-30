/* SoberClient Free/Violet, GPL-3.0-or-later.
 * Source: modules/elytrafly/ElytraFlightMode.java, supported movement methods.
 * Packet, inventory and camera operations are owned by Cinder's existing authority adapter.
 */
package dev.cinder.acoff.source;
import dev.cinder.visuals.ElytraFlyModule.Rules;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;
public final class ElytraFlightMode {
   public double velX,velY,velZ;
   public Vec3d forward,right;
   protected double acceleration;
   private Rules rules;
   private boolean moving;
   public Vec3d move(PlayerEntity player,PlayerInput input,Vec3d velocity,Rules rules) {
      this.rules=rules;
      this.forward=Vec3d.fromPolar(0,player.getYaw()).multiply(0.1);
      this.right=Vec3d.fromPolar(0,player.getYaw()+90).multiply(0.1);
      this.velX=0;this.velY=velocity.y;this.velZ=0;
      this.moving=input.forward() != input.backward() || input.left() != input.right();
      this.handleAcceleration();
      this.handleFallMultiplier();
      this.handleHorizontalSpeed(input);
      this.handleVerticalSpeed(input);
      return new Vec3d(velX,velY,velZ);
   }
   public void handleHorizontalSpeed(PlayerInput input) {
      boolean a = false;
      boolean b = false;
      if (input.forward()) {
         this.velX = this.velX + this.forward.x * this.getSpeed() * 10.0;
         this.velZ = this.velZ + this.forward.z * this.getSpeed() * 10.0;
         a = true;
      } else if (input.backward()) {
         this.velX = this.velX - this.forward.x * this.getSpeed() * 10.0;
         this.velZ = this.velZ - this.forward.z * this.getSpeed() * 10.0;
         a = true;
      }

      if (input.right()) {
         this.velX = this.velX + this.right.x * this.getSpeed() * 10.0;
         this.velZ = this.velZ + this.right.z * this.getSpeed() * 10.0;
         b = true;
      } else if (input.left()) {
         this.velX = this.velX - this.right.x * this.getSpeed() * 10.0;
         this.velZ = this.velZ - this.right.z * this.getSpeed() * 10.0;
         b = true;
      }

      if (a && b) {
         double diagonal = 1.0 / Math.sqrt(2.0);
         this.velX *= diagonal;
         this.velZ *= diagonal;
      }
   }

   public void handleVerticalSpeed(PlayerInput input) {
      if (input.jump()) {
         this.velY = this.velY + 0.5 * rules.verticalSpeed();
      } else if (input.sneak()) {
         this.velY = this.velY - 0.5 * rules.verticalSpeed();
      }
   }

   public void handleFallMultiplier() {
      if (this.velY < 0.0) {
         this.velY = this.velY * rules.fallMultiplier();
      } else if (this.velY > 0.0) {
         this.velY = 0.0;
      }
   }

   public void handleAcceleration() {
      if (!rules.acceleration() || !moving) {
         acceleration = 0.0;
         return;
      }
      if (acceleration == 0.0) acceleration = rules.accelerationStart();
      acceleration = Math.min(acceleration + rules.accelerationStep() * 0.1, rules.horizontalSpeed());
   }

   public void zeroAcceleration() {
      this.acceleration = 0.0;
   }

   protected double getSpeed() {
      return rules.acceleration() ? this.acceleration : rules.horizontalSpeed();
   }
}
