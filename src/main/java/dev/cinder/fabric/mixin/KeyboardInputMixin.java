package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import dev.cinder.visuals.SprintTapModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Unique;
import dev.cinder.visuals.InvMoveModule;
import dev.cinder.visuals.SneakInputCoordinator;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Read physical input before vanilla snapshots it; add automatic sneaking to PlayerInput. */
@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin {
    @Unique private SprintTapModule.Mode cinder$spacingMode;
    @Unique private SprintTapModule.Mode cinder$forwardMode;

    @WrapMethod(method = "tick")
    private void cinder$sprintTap(Operation<Void> tick) {
        InvMoveModule.refreshForInput();
        var spacing = FabricVisualRuntime.sprintTap();
        var forwardTap = FabricVisualRuntime.forwardTap();
        var client = MinecraftClient.getInstance();
        var freecam = dev.cinder.visuals.FreecamModule.instance;
        if (freecam != null && freecam.active()) {
            if (spacing != null) spacing.restore();
            if (forwardTap != null) forwardTap.restore();
            tick.call();
            return;
        }
        cinder$forwardMode = forwardTap == null ? null : forwardTap.movementMode(client);
        cinder$spacingMode = spacing == null || cinder$forwardMode != null ? null : spacing.movementMode(client);
        var back = client.options.backKey;
        var forward = client.options.forwardKey;
        boolean ownsBack = cinder$spacingMode == SprintTapModule.Mode.Legit;
        boolean ownsForward = cinder$forwardMode == SprintTapModule.Mode.Legit;
        boolean wasBackPressed = ownsBack && back.isPressed();
        boolean wasForwardPressed = ownsForward && forward.isPressed();
        try {
            if (ownsBack) back.setPressed(true);
            if (ownsForward) forward.setPressed(false);
            tick.call();
        } catch (RuntimeException | Error failure) {
            if (spacing != null) spacing.restore();
            if (forwardTap != null) forwardTap.restore();
            throw failure;
        } finally {
            if (ownsBack) back.setPressed(wasBackPressed);
            if (ownsForward) forward.setPressed(wasForwardPressed);
            cinder$spacingMode = null;
            cinder$forwardMode = null;
        }
    }

    @ModifyArgs(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/PlayerInput;<init>(ZZZZZZZ)V"))
    private void cinder$edgeSneak(Args args) {
        var freecam = dev.cinder.visuals.FreecamModule.instance;
        if (freecam != null && freecam.active()) return;
        if (cinder$spacingMode == SprintTapModule.Mode.Input) args.set(1, true);
        if (cinder$forwardMode == SprintTapModule.Mode.Input) args.set(0, false);
        FabricVisualRuntime.updateSafeWalkSneak(
                (boolean) args.get(0), (boolean) args.get(1),
                (boolean) args.get(2), (boolean) args.get(3));
        FabricVisualRuntime.updateBridgerInput((boolean) args.get(0), (boolean) args.get(1),
                (boolean) args.get(2), (boolean) args.get(3), (boolean) args.get(5));
        args.set(5, SneakInputCoordinator.effective((boolean) args.get(5)));
        if(FabricVisualRuntime.autoJumpInput((boolean)args.get(0),(boolean)args.get(1),
                (boolean)args.get(2),(boolean)args.get(3),(boolean)args.get(4),(boolean)args.get(5),(boolean)args.get(6)))
            args.set(4,true);
    }
}
