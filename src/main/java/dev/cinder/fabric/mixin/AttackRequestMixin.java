package dev.cinder.fabric.mixin;
import dev.cinder.fabric.effects.AttackInputTracker;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(MinecraftClient.class)
abstract class AttackRequestMixin {
    @Inject(method="doAttack", at=@At("HEAD"))
    private void cinder$recordAttack(CallbackInfoReturnable<Boolean> cir) { AttackInputTracker.request(); }
}
