package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Copies only the two original 1.8.9 crit particle categories. Recursion
 * guard stops the generated copies from generating more copies themselves.
 */
@Mixin(ParticleManager.class)
public abstract class ParticleMultiplierMixin {
    @Unique private boolean cinder$addingCopies;

    @Inject(method = "addToBatch", at = @At("HEAD"), cancellable = true)
    private void cinder$hideVanillaParticles(CallbackInfo callback) {
        if (FabricVisualRuntime.optimizerHides("particles")) callback.cancel();
    }

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("RETURN"))
    private void cinder$multiplyCritParticles(ParticleEffect effect, double x, double y, double z,
                                             double vx, double vy, double vz,
                                             CallbackInfoReturnable<Particle> cir) {
        if (cinder$addingCopies || cir.getReturnValue() == null) return;
        int copies = FabricVisualRuntime.extraCritParticles(effect);
        if (copies <= 0) return;
        cinder$addingCopies = true;
        try {
            ParticleManager particles = (ParticleManager) (Object) this;
            for (int i = 0; i < copies; i++) {
                particles.addParticle(effect, x, y, z, vx, vy, vz);
            }
        } finally {
            cinder$addingCopies = false;
        }
    }
}
