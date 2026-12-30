package dev.cinder.fabric.mixin;

import dev.cinder.visuals.FreecamModule;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Detached render camera: the player itself and network position remain unchanged. */
@Mixin(Camera.class)
abstract class FreecamCameraMixin {
    @Shadow private boolean thirdPerson;
    @Shadow protected abstract void setPos(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void cinder$applyFreecam(World area, Entity entity, boolean thirdPerson,
            boolean inverseView, float tickProgress, CallbackInfo ci) {
        var freecam = FreecamModule.instance;
        if (freecam == null || !freecam.active()) return;
        this.thirdPerson = freecam.showBody();
        setPos(freecam.getX(tickProgress), freecam.getY(tickProgress), freecam.getZ(tickProgress));
        setRotation(freecam.getYaw(), freecam.getPitch());
    }
}
