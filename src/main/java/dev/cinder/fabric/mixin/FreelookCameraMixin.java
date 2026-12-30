package dev.cinder.fabric.mixin;

import dev.cinder.visuals.FreecamModule;
import dev.cinder.visuals.FreelookModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Camera placement and vanilla collision clipping ported from SoberClient CameraMixin. */
@Mixin(Camera.class)
abstract class FreelookCameraMixin {
    @Shadow private float cameraY;
    @Shadow private float lastCameraY;
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void moveBy(float x, float y, float z);
    @Shadow private float clipToSpace(float distance) { throw new AssertionError(); }

    @Inject(method = "update", at = @At("TAIL"))
    private void cinder$applyOriginalFreelook(World area, Entity focusedEntity, boolean thirdPerson,
            boolean inverseView, float tickProgress, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (focusedEntity != mc.player) return;
        FreecamModule freecam = FreecamModule.instance;
        if (freecam != null && freecam.active()) return;
        FreelookModule freelook = FreelookModule.instance;
        if (freelook == null || (!freelook.refresh() && !freelook.exiting())) return;

        setRotation(freelook.yaw(), freelook.pitch());
        Vec3d cameraPosition = focusedEntity.getLerpedPos(tickProgress)
                .add(0.0, MathHelper.lerp(tickProgress, lastCameraY, cameraY), 0.0);
        setPos(cameraPosition);

        float wantedDistance = (float) freelook.distance();
        float cameraDistance = freelook.ignoreWalls() ? wantedDistance : clipToSpace(wantedDistance);
        moveBy(-cameraDistance, 0.0F, 0.0F);
    }
}