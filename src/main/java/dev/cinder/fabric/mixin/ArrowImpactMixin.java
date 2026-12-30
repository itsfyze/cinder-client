package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PersistentProjectileEntity.class)
abstract class ArrowImpactMixin {
    @Shadow protected abstract boolean isInGround();

    @Unique private boolean cinder$observedFlight;
    @Unique private boolean cinder$wasInGround;

    @Inject(method = "tick", at = @At("TAIL"))
    private void cinder$landing(CallbackInfo ci) {
        var projectile = (PersistentProjectileEntity) (Object) this;
        if (!projectile.getEntityWorld().isClient()) return;
        boolean inGround = isInGround();
        if (inGround && !cinder$wasInGround && cinder$observedFlight) {
            FabricVisualRuntime.projectileImpact(projectile);
        }
        if (!inGround && projectile.getVelocity().lengthSquared() > 1e-4) {
            cinder$observedFlight = true;
        }
        cinder$wasInGround = inGround;
    }
}
