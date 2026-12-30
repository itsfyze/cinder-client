/* SoberClient Free/Violet GPL-3.0-or-later; original vehicle input/vector calculations and settings. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.module.Category;
import dev.cinder.basefinding.parity.module.Module;
import dev.cinder.basefinding.parity.setting.BoolSetting;
import dev.cinder.basefinding.parity.setting.IntSetting;
import dev.cinder.basefinding.parity.setting.Setting;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;

public class Boatfly extends Module {
   private final Setting<Integer> speed = this.add(new IntSetting("Speed", "Horizontal flying speed, in blocks per second.", 20, 1, 100));
   private final Setting<Integer> verticalSpeed = this.add(
      new IntSetting("Vertical Speed", "How fast you rise or sink with the height key, the up key or the down key, in blocks per second.", 10, 1, 60)
   );
   private final Setting<Boolean> phase = this.add(
      new BoolSetting(
         "Phase", "Phase is available only in private authoritative worlds; multiplayer uses normal collisions.", false
      )
   );
   private final Setting<Boolean> turn = this.add(new BoolSetting("Face Look Direction", "Turns the boat to where you are looking.", true));
   private final Setting<Boolean> allVehicles = this.add(
      new BoolSetting("All Vehicles", "Also flies with horses, pigs, striders and other rideable mobs, not only boats.", false)
   );

   public Boatfly() {
      super(
         "Boatfly",
         "Fly with a boat. WASD moves, hold the sprint key (Ctrl) and look up or down to change height, jump (Space) gets you out. All keys can be changed in the settings. Remote movement remains subject to server rules and validation.",
         Category.MOVEMENT
      );
   }

   public void configure(int speed,int vertical,boolean phase,boolean turn,boolean allVehicles) {
      this.speed.set(speed);this.verticalSpeed.set(vertical);this.phase.set(phase);this.turn.set(turn);this.allVehicles.set(allVehicles);
   }
   public Vec3d movement(PlayerEntity player,PlayerInput input,boolean height,boolean up,boolean down) {
      double vertical=0.0;
      if(height){
         double pitch=Math.sin(Math.toRadians(player.getPitch()));
         if(Math.abs(pitch)>0.15)vertical=-pitch;
      }
      if(up!=down)vertical=up?1.0:-1.0;
      return this.horizontal(player.getYaw(),this.speed.get().intValue()/20.0,input)
         .add(0.0,vertical*this.verticalSpeed.get().intValue()/20.0,0.0);
   }

   private Vec3d horizontal(float yaw,double speed,PlayerInput input) {
      double forward = 0.0;
      double side = 0.0;
      if (input.forward()) {
         forward++;
      }

      if (input.backward()) {
         forward--;
      }

      if (input.left()) {
         side++;
      }

      if (input.right()) {
         side--;
      }

      if (forward == 0.0 && side == 0.0) {
         return Vec3d.ZERO;
      }

      double length = Math.sqrt(forward * forward + side * side);
      forward /= length;
      side /= length;
      double radians = Math.toRadians(yaw);
      double sin = Math.sin(radians);
      double cos = Math.cos(radians);
      return new Vec3d((-sin * forward + cos * side) * speed, 0.0, (cos * forward + sin * side) * speed);
   }
   public String getInfoString() {
      return this.phase.get() ? this.speed.get() + " bps, Phase" : this.speed.get() + " bps";
   }
}
