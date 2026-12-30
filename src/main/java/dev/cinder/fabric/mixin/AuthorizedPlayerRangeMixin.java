package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerEntity.class)
abstract class AuthorizedPlayerRangeMixin {
    @ModifyReturnValue(method = "getOffGroundSpeed", at = @At("RETURN"))
    private float cinder$horizontalFlight(float original) {
        var player = (PlayerEntity) (Object) this;
        if (!(player instanceof ClientPlayerEntity local) || local != MinecraftClient.getInstance().player) return original;
        var fly = FabricVisualRuntime.fly();
        float granted=fly == null || !local.getAbilities().flying ? original : fly.horizontal(original, local);
        return dev.cinder.fabric.effects.LocalMovementParityRuntime.grantedFlightSpeed(local,granted);
    }

    @ModifyReturnValue(method = "getBlockInteractionRange", at = @At("RETURN"))
    private double cinder$limitBlockRange(double original) { return cinder$limit(original, true); }

    @ModifyReturnValue(method = "getEntityInteractionRange", at = @At("RETURN"))
    private double cinder$limitEntityRange(double original) { return cinder$limit(original, false); }

    private double cinder$limit(double original, boolean block) {
        var player = (PlayerEntity) (Object) this;
        if (!(player instanceof ClientPlayerEntity local) || local != MinecraftClient.getInstance().player) return original;
        var reach = FabricVisualRuntime.reach();
        return reach == null ? original : reach.limit(local, original, block);
    }
}
