/* SoberClient Free/Violet GPL-3.0-or-later; mapped fluid rules, collision, and post-tick body. */
package dev.cinder.acoff.source;

import dev.cinder.basefinding.parity.event.Stage;
import dev.cinder.basefinding.parity.event.impl.TickEvent;
import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.ModuleCategory;
import dev.cinder.basefinding.parity.setting.lite.BooleanSetting;
import dev.cinder.basefinding.parity.setting.lite.ModeSetting;
import dev.cinder.basefinding.parity.setting.lite.NumberSetting;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.entity.passive.StriderEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.state.property.Properties;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import dev.cinder.visuals.JesusModule.Rules;

public final class Jesus extends BusModule {
   private static final String SOLID = "Solid";
   private static final String IGNORE = "Ignore";
   private static final double ASCEND_SPEED = 0.11;
   private final BooleanSetting powderSnow = this.addSetting("powder-snow", new BooleanSetting("Powder Snow", true));
   private final ModeSetting waterMode = this.addSetting("water-mode", new ModeSetting("Water Mode", "Solid", "Solid", "Ignore"));
   private final BooleanSetting dipIfBurning = this.addSetting("dip-if-burning", new BooleanSetting("Dip If Burning", true));
   private final BooleanSetting dipOnSneakWater = this.addSetting("water-dip-on-sneak", new BooleanSetting("Water Dip On Sneak", true));
   private final BooleanSetting dipOnFallWater = this.addSetting("water-dip-on-fall", new BooleanSetting("Water Dip On Fall", true));
   private final NumberSetting dipFallHeightWater = this.addSetting(
      "water-dip-fall-height", new NumberSetting("Water Dip Fall Height", 4.0F, 1.0F, 255.0F).step(1.0F)
   );
   private final ModeSetting lavaMode = this.addSetting("lava-mode", new ModeSetting("Lava Mode", "Solid", "Solid", "Ignore"));
   private final BooleanSetting dipIfFireResistant = this.addSetting("dip-if-resistant", new BooleanSetting("Dip If Resistant", true));
   private final BooleanSetting dipOnSneakLava = this.addSetting("lava-dip-on-sneak", new BooleanSetting("Lava Dip On Sneak", true));
   private final BooleanSetting dipOnFallLava = this.addSetting("lava-dip-on-fall", new BooleanSetting("Lava Dip On Fall", true));
   private final NumberSetting dipFallHeightLava = this.addSetting(
      "lava-dip-fall-height", new NumberSetting("Lava Dip Fall Height", 4.0F, 1.0F, 255.0F).step(1.0F)
   );

   public Jesus() {
      super("jesus", "Jesus", "Walk on liquids and powder snow like Jesus.", ModuleCategory.MOVEMENT);
      this.dipIfBurning.visibleWhen(() -> this.waterMode.is("Solid"));
      this.dipOnSneakWater.visibleWhen(() -> this.waterMode.is("Solid"));
      this.dipOnFallWater.visibleWhen(() -> this.waterMode.is("Solid"));
      this.dipFallHeightWater.visibleWhen(() -> this.waterMode.is("Solid") && this.dipOnFallWater.get());
      this.dipIfFireResistant.visibleWhen(() -> this.lavaMode.is("Solid"));
      this.dipOnSneakLava.visibleWhen(() -> this.lavaMode.is("Solid"));
      this.dipOnFallLava.visibleWhen(() -> this.lavaMode.is("Solid"));
      this.dipFallHeightLava.visibleWhen(() -> this.lavaMode.is("Solid") && this.dipOnFallLava.get());
   }


   public void configure(Rules rules) {
      powderSnow.set(rules.powderSnow());waterMode.set(rules.waterMode().name());lavaMode.set(rules.lavaMode().name());
      dipIfBurning.set(rules.dipIfBurning());dipOnSneakWater.set(rules.waterDipOnSneak());
      dipOnFallWater.set(rules.waterDipOnFall());dipFallHeightWater.set(rules.waterDipFallHeight());
      dipIfFireResistant.set(rules.dipIfResistant());dipOnSneakLava.set(rules.lavaDipOnSneak());
      dipOnFallLava.set(rules.lavaDipOnFall());dipFallHeightLava.set(rules.lavaDipFallHeight());
   }
   private static void setVelocityY(Entity entity, double y) {
      Vec3d v = entity.getVelocity();
      entity.setVelocity(v.x, y, v.z);
   }

   public boolean waterShouldBeSolid(PlayerEntity player,PlayerInput input) {
      if (player.isSpectator() || player.getAbilities().flying) {
         return false;
      } else if (player.getVehicle() instanceof AbstractBoatEntity) {
         return false;
      } else if (this.dipIfBurning.get() && player.isOnFire()) {
         return false;
      } else if (this.dipOnSneakWater.get() && input.sneak()) {
         return false;
      } else {
         return this.dipOnFallWater.get() && player.fallDistance > this.dipFallHeightWater.getInt() ? false : this.waterMode.is("Solid");
      }
   }

   public boolean lavaShouldBeSolid(PlayerEntity player,PlayerInput input) {
      if (player.isSpectator() || player.getAbilities().flying) {
         return false;
      } else if (player.getVehicle() instanceof StriderEntity) {
         return false;
      } else if (this.isLavaDangerous(player) && this.lavaMode.is("Solid")) {
         return true;
      } else if (this.dipOnSneakLava.get() && input.sneak()) {
         return false;
      } else {
         return this.dipOnFallLava.get() && player.fallDistance > this.dipFallHeightLava.getInt() ? false : this.lavaMode.is("Solid");
      }
   }

   private boolean isLavaDangerous(PlayerEntity player) {
      if (!this.dipIfFireResistant.get()) {
         return true;
      }

      StatusEffectInstance fireResistance = player.getStatusEffect(StatusEffects.FIRE_RESISTANCE);
      return fireResistance == null ? true : !(fireResistance.isInfinite() || fireResistance.getDuration() > 300.0 * player.getAttributeValue(EntityAttributes.BURNING_TIME));
   }

   public int onPostTick(PlayerEntity player,PlayerInput input,boolean bubbleColumn,int ascending) {
      if (player != null
         && player.getEntityWorld() != null
         && !player.isSwimming() && !player.getAbilities().flying
         && (!player.isTouchingWater() || this.waterShouldBeSolid(player,input))
         && (!player.isInLava() || this.lavaShouldBeSolid(player,input))) {
         Entity moving = (Entity)(player.hasVehicle() ? player.getVehicle() : player);
         if (moving != null) {
            if (bubbleColumn) {
               if (input.jump() && moving.getVelocity().y < 0.11) {
                  setVelocityY(moving, 0.11);
               }
            } else if (!moving.isTouchingWater() && !moving.isInLava()) {
               BlockState below = moving.getEntityWorld().getBlockState(moving.getBlockPos().down());
               boolean waterlogged = below.getOrEmpty(Properties.WATERLOGGED).orElse(false);
               if (ascending == 0) {
                  setVelocityY(moving, 0.11);
               } else if (ascending == 1 && (below.isOf(Blocks.WATER) || below.isOf(Blocks.LAVA) || waterlogged)) {
                  setVelocityY(moving, 0.0);
               }

               if (ascending < 2) ascending++;
            } else {
               setVelocityY(moving, 0.11);
               ascending = 0;
            }
         }
      }
      return ascending;
   }

   public boolean canWalkOnFluid(PlayerEntity player, PlayerInput input, FluidState fluid) {
      return !player.hasVehicle() && (fluid.isIn(FluidTags.WATER) && waterShouldBeSolid(player,input)
         || fluid.isIn(FluidTags.LAVA) && lavaShouldBeSolid(player,input));
   }

   public VoxelShape collisionShape(PlayerEntity player, PlayerInput input, BlockState state, BlockPos pos, VoxelShape shape) {
      FluidState fluid = state.getFluidState();
      if (fluid.isEmpty()) return shape;
      if ((state.isOf(Blocks.WATER) || fluid.getFluid() == Fluids.WATER)
          && !player.isTouchingWater() && waterShouldBeSolid(player,input)
          && pos.getY() <= player.getY() - 1.0) {
         return VoxelShapes.fullCube();
      } else {
         return !state.isOf(Blocks.LAVA) || player.isInLava() || !lavaShouldBeSolid(player,input)
            || !isLavaDangerous(player) && !(pos.getY() <= player.getY() - 1.0)
            ? shape : VoxelShapes.fullCube();
      }
   }

   public boolean canWalkOnPowderSnow(){return this.powderSnow.get();}
}
