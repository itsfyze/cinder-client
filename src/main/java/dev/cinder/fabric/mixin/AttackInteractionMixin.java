package dev.cinder.fabric.mixin;
import dev.cinder.fabric.effects.AttackInputTracker;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ClientPlayerInteractionManager.class)
abstract class AttackInteractionMixin {
    @Inject(method = "attackEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerEntity;attack(Lnet/minecraft/entity/Entity;)V"))
    private void cinder$scheduleSprintTap(PlayerEntity player, Entity target, CallbackInfo ci) {
        var client = MinecraftClient.getInstance();
        var spacing = FabricVisualRuntime.sprintTap();
        var forward = FabricVisualRuntime.forwardTap();
        // An existing pulse owns movement. When idle, try WTap first.
        if (spacing != null && spacing.busy() || forward != null && forward.busy()) return;
        if (forward != null) forward.onAttack(client, player, target);
        if (spacing != null && (forward == null || !forward.busy())) spacing.onAttack(client, player, target);
    }

    @Inject(method="attackEntity", at=@At("HEAD"))
    private void cinder$recordInteraction(PlayerEntity player, Entity target, CallbackInfo ci) { AttackInputTracker.interaction(); }
}
