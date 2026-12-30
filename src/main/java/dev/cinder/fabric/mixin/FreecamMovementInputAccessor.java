package dev.cinder.fabric.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec2f;
import net.minecraft.client.input.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin(Input.class)
public interface FreecamMovementInputAccessor {
   @Accessor("movementVector")
   void cinder$setMoveVector(Vec2f var1);
}
