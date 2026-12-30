package dev.cinder.fabric.mixin;

import dev.cinder.visuals.XrayModule;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Render all selected ore faces even if the neighboring terrain is visually solid.
 * With the exposed-faces-only rule active, faces are left to vanilla culling: a face
 * next to a non-opaque block still draws, while buried faces stay hidden, matching
 * the positioned Sodium path's outcome. Documented residual difference: Sodium also
 * draws the rock-facing faces of an exposed ore; the position-less vanilla injection
 * point cannot know the block's other neighbors, so those faces cull.
 */
@Mixin(Block.class)
abstract class XrayOreFaceMixin {
    @Inject(method = "shouldDrawSide", at = @At("HEAD"), cancellable = true)
    private static void cinder$showSelectedOreFace(BlockState state, BlockState neighbor,
            Direction side, CallbackInfoReturnable<Boolean> cir) {
        if (XrayModule.isWhitelisted(state) && !XrayModule.exposedOnlyActive()) cir.setReturnValue(true);
    }
}
