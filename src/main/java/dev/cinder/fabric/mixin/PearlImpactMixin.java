package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderPearlEntity.class)
abstract class PearlImpactMixin {
    @Unique private boolean cinder$reportedCollision;

    @Inject(method = "onCollision", at = @At("HEAD"))
    private void cinder$pearlImpact(HitResult hit, CallbackInfo ci) {
        var pearl = (EnderPearlEntity) (Object) this;
        if (!pearl.getEntityWorld().isClient() || cinder$reportedCollision) return;
        cinder$reportedCollision = true;
        FabricVisualRuntime.pearlCollision(pearl, hit.getPos());
    }
}
