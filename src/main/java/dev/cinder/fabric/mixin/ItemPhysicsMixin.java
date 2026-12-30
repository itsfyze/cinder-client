package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.ItemRenderStateAccess;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.entity.state.ItemStackEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
abstract class ItemPhysicsMixin {
    private static final String RENDER = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;"
            + "Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;"
            + "Lnet/minecraft/client/render/state/CameraRenderState;)V";

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;"
            + "Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void cinder$captureItemMotion(ItemEntity item, ItemEntityRenderState state, float tickProgress, CallbackInfo ci) {
        var camera = MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
        var motion = (ItemRenderStateAccess) state;
        double distanceSquared = camera.squaredDistanceTo(item.getX(), item.getY(), item.getZ());
        motion.cinder$setItemMotion(item.isOnGround(), (float) item.getVelocity().horizontalLength(), distanceSquared);
    }

    @ModifyArg(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"), index = 1)
    private float cinder$replaceRestingBob(float y, @Local(argsOnly = true) ItemEntityRenderState state) {
        return cinder$isSettled(state) ? 0f : y;
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/ItemEntity;getRotation(FF)F"))
    private float cinder$itemYaw(float age, float offset, Operation<Float> original,
                                 @Local(argsOnly = true) ItemEntityRenderState state) {
        if (cinder$isSettled(state)) return offset;
        var motion = (ItemRenderStateAccess) state;
        var settings = FabricVisualRuntime.itemPhysics(motion.cinder$distanceSquared());
        return original.call(settings != null && !motion.cinder$onGround() ? age * settings.spinSpeed : age, offset);
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/entity/ItemEntityRenderer;render("
                    + "Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;"
                    + "ILnet/minecraft/client/render/entity/state/ItemStackEntityRenderState;Lnet/minecraft/util/math/random/Random;"
                    + "Lnet/minecraft/util/math/Box;)V"))
    private void cinder$renderItem(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                  ItemStackEntityRenderState stack, Random random, Box bounds,
                                  Operation<Void> original, @Local(argsOnly = true) ItemEntityRenderState state) {
        var motion = (ItemRenderStateAccess) state;
        var settings = FabricVisualRuntime.itemPhysics(motion.cinder$distanceSquared());
        if (settings != null && settings.landing && motion.cinder$onGround()) {
            cinder$renderRestingStack(matrices, queue, light, stack, random, bounds, settings.intensity);
            return;
        }
        if (settings != null && !motion.cinder$onGround()) {
            float angle = state.age * 16f * settings.spinSpeed * (1f + motion.cinder$speed());
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(angle * settings.intensity % 360f));
        }
        original.call(matrices, queue, light, stack, random, bounds);
    }

    @Unique
    private static boolean cinder$isSettled(ItemEntityRenderState state) {
        var motion = (ItemRenderStateAccess) state;
        var settings = FabricVisualRuntime.itemPhysics(motion.cinder$distanceSquared());
        return settings != null && settings.landing && motion.cinder$onGround();
    }

    @Unique
    private static void cinder$renderRestingStack(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                                   ItemStackEntityRenderState stack, Random random, Box bounds, float intensity) {
        boolean flat = bounds.getLengthZ() <= 0.0625;
        float tilt = Math.clamp(intensity, 0f, 1f) * (flat ? (float) (Math.PI / 2) : 0.14f);
        float cos = (float) Math.cos(tilt);
        float sin = (float) Math.sin(tilt);
        double bottom = Math.min(bounds.minY * cos, bounds.maxY * cos)
                + Math.min(-bounds.minZ * sin, -bounds.maxZ * sin);
        double layerHeight = bounds.getLengthY() * Math.abs(cos) + bounds.getLengthZ() * sin;
        random.setSeed(stack.seed);
        for (int i = 0; i < stack.renderedAmount; i++) {
            matrices.push();
            try {
                double x = i == 0 ? 0 : (random.nextFloat() - .5) * (flat ? .11 : .19);
                double z = i == 0 ? 0 : (random.nextFloat() - .5) * (flat ? .10 : .19);
                double pile = flat && tilt > 1.5f ? i * Math.max(.003, layerHeight * .85) : 0;
                matrices.translate(x, .002 - bottom + pile, z);
                matrices.multiply(RotationAxis.POSITIVE_X.rotation(tilt));
                stack.itemRenderState.render(matrices, queue, light, OverlayTexture.DEFAULT_UV, stack.outlineColor);
            } finally {
                matrices.pop();
            }
        }
    }
}


