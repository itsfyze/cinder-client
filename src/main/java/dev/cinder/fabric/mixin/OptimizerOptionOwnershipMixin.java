package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A setter attempt relinquishes ownership even if vanilla's equality check skips its callback. */
@Mixin(SimpleOption.class)
abstract class OptimizerOptionOwnershipMixin {
    @Inject(method = "setValue(Ljava/lang/Object;)V", at = @At("HEAD"))
    private void cinder$optionWritten(Object value, CallbackInfo ci) {
        var optimizer = FabricVisualRuntime.fpsOptimizer();
        var option = (SimpleOption<?>)(Object)this;
        if (optimizer != null) optimizer.optionWritten(option);
        dev.cinder.expansion.ExpansionBridge.optionWritten(option);
    }
}
