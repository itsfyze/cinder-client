/* SoberClient Free/Violet GPL-3.0-or-later; original supported boat movement and collision query. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.event.Stage;
import dev.cinder.basefinding.parity.event.impl.TickEvent;
import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.ModuleCategory;
import dev.cinder.basefinding.parity.setting.lite.NumberSetting;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.BlockState;
import net.minecraft.util.shape.VoxelShape;

public final class BoatNoclip extends BusModule {
   private final NumberSetting speed = this.addSetting("speed", new NumberSetting("Speed", 10.0F, 0.0F, 50.0F).step(0.5F));
   private final NumberSetting speedInsideBlocks = this.addSetting(
      "speed-inside-blocks", new NumberSetting("Speed Inside Blocks", 5.0F, 0.0F, 50.0F).step(0.5F)
   );
   private final NumberSetting verticalSpeed = this.addSetting("vertical-speed", new NumberSetting("Vertical Speed", 6.0F, 0.0F, 20.0F).step(0.5F));
   private final NumberSetting fallSpeed = this.addSetting("fall-speed", new NumberSetting("Fall Speed", 0.0F, 0.0F, 10.0F).step(0.1F));

   public BoatNoclip() {
      super("boat-noclip", "Boat Noclip", "Fly your boat through blocks and entities.", ModuleCategory.MOVEMENT);
   }


   public void configure(float speed,float inside,float vertical,float fall){
      this.speed.set(speed);this.speedInsideBlocks.set(inside);this.verticalSpeed.set(vertical);this.fallSpeed.set(fall);
   }

   public Vec3d boatMovement(AbstractBoatEntity boat,PlayerEntity player,PlayerInput input,boolean jump,boolean down) {
      double blocksPerSecond = isInsideBlock(boat,player) ? this.speedInsideBlocks.get() : this.speed.get();
      Vec3d horizontal = EntityControlVehicleHook.horizontalVelocity(player,input,blocksPerSecond);
      double velY = 0.0;
      if (jump) {
         velY += this.verticalSpeed.get() / 20.0;
      }
      if (down) {
         velY -= this.verticalSpeed.get() / 20.0;
      } else {
         velY -= this.fallSpeed.get() / 20.0;
      }
      return new Vec3d(horizontal.x,velY,horizontal.z);
   }

   private static boolean isInsideBlock(AbstractBoatEntity boat,PlayerEntity player) {
      var world = boat.getEntityWorld();
      Box boatBox = boat.getBoundingBox();
      Box box = boatBox.contract(0.0,0.05,0.0).expand(0.5,0.0,0.5);
      BlockPos.Mutable pos = new BlockPos.Mutable();
      for (int x=MathHelper.floor(box.minX);x<=MathHelper.floor(box.maxX);x++) {
         for (int y=MathHelper.floor(box.minY);y<=MathHelper.floor(box.maxY);y++) {
            for (int z=MathHelper.floor(box.minZ);z<=MathHelper.floor(box.maxZ);z++) {
               BlockState state=world.getBlockState(pos.set(x,y,z));
               if(!state.isAir()){
                  VoxelShape shape=state.getCollisionShape(world,pos,ShapeContext.absent());
                  if(!shape.isEmpty() && boatBox.intersects(shape.getBoundingBox().offset(pos)))return true;
               }
            }
         }
      }
      for(Entity other:world.getOtherEntities(boat,box)){
         if(other!=player && !other.isConnectedThroughVehicle(boat) && !boat.isConnectedThroughVehicle(other)
            && other.isAlive() && other.getBoundingBox().intersects(box))return true;
      }
      return false;
   }
}
