package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.LocalJesusRuntime.MotionState;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntity.class)
abstract class JesusPlayerMixin implements MotionState {
    @Unique private boolean cinder$bubbleColumn;
    @Unique private int cinder$ascentTicks = 2;

    @Inject(method = {"onBubbleColumnCollision", "onBubbleColumnSurfaceCollision"}, at = @At("HEAD"))
    private void cinder$observeBubbleColumn(CallbackInfo ci) {
        cinder$markBubbleColumn();
    }

    @Override public void cinder$markBubbleColumn() { cinder$bubbleColumn = true; }

    @Override public boolean cinder$consumeBubbleColumn() {
        boolean present = cinder$bubbleColumn;
        cinder$bubbleColumn = false;
        return present;
    }

    @Override public int cinder$ascentTicks() { return cinder$ascentTicks; }
    @Override public void cinder$setAscentTicks(int ticks) { cinder$ascentTicks = ticks; }
}
