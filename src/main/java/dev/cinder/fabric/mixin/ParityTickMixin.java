package dev.cinder.fabric.mixin;
import dev.cinder.basefinding.parity.compat.LegacyBridge;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MinecraftClient.class)
public abstract class ParityTickMixin {
    @Inject(method="tick", at=@At("HEAD"))
    private void cinder$parityStart(CallbackInfo ci) { LegacyBridge.beginTick((MinecraftClient)(Object)this); }
    @Inject(method="tick", at=@At("RETURN"))
    private void cinder$parityEnd(CallbackInfo ci) { LegacyBridge.endTick(); }
}