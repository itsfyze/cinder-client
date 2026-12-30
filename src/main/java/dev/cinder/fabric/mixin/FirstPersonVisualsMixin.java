package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds Cinder's optional first-person item poses without replacing the vanilla renderer.
 * Balanced push/pop keeps transforms from leaking into the next rendered hand.
 */
@Mixin(HeldItemRenderer.class)
abstract class FirstPersonVisualsMixin {
    @Shadow private ItemStack mainHand;

    @Redirect(method = "updateHeldItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getHandEquippingProgress(F)F"))
    private float cinder$preserveEquippedItem(net.minecraft.client.network.ClientPlayerEntity player, float tickDelta) {
        if (mainHand == player.getMainHandStack() && FabricVisualRuntime.customMainHandSwing()) return 1f;
        return player.getHandEquippingProgress(tickDelta);
    }

    private static final String RENDER =
            "renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FF"
            + "Lnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;F"
            + "Lnet/minecraft/client/util/math/MatrixStack;"
            + "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V";

    @Inject(method = "swingArm", at = @At("HEAD"), cancellable = true)
    private void cinder$replaceSwing(float progress, MatrixStack matrices, int armSign,
                                     net.minecraft.util.Arm arm, CallbackInfo ci) {
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        if (player == null || player.isUsingItem()) return;
        // WHACK must be applied after vanilla's equip transform, at its original
        // swingArm hook. Applying it at renderFirstPersonItem HEAD moved the item
        // outside of the camera frustum for several custom modes.
        var pose = FabricVisualRuntime.firstPersonSwing(arm == player.getMainArm(), progress);
        if (pose == null) return;
        int side = arm == net.minecraft.util.Arm.RIGHT ? 1 : -1;
        matrices.translate(side * pose.x(), pose.y(), pose.z());
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) (side * (pose.yaw() + pose.pivot()))));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) (side * pose.roll())));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) pose.pitch()));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) (-side * pose.pivot())));
        ci.cancel();
    }
    @Inject(method = RENDER, at = @At("HEAD"))
    private void cinder$beginPose(AbstractClientPlayerEntity player, float tickProgress, float pitch,
                                  Hand hand, float swingProgress, ItemStack stack, float equipProgress,
                                  MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                  CallbackInfo ci) {
        matrices.push();
        var arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        FabricVisualRuntime.applyInspect(hand, stack, arm == net.minecraft.util.Arm.RIGHT ? 1 : -1,
            equipProgress, swingProgress, matrices);
        var pose = FabricVisualRuntime.firstPersonPose(hand, equipProgress, tickProgress);
        if (pose == null) return;
        matrices.translate(pose.x(), pose.y(), pose.z());
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pose.pitch()));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(pose.yaw()));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(pose.roll()));
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void cinder$endPose(AbstractClientPlayerEntity player, float tickProgress, float pitch,
                                Hand hand, float swingProgress, ItemStack stack, float equipProgress,
                                MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                CallbackInfo ci) {
        matrices.pop();
    }
}
