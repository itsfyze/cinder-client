package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.cinder.fabric.effects.IdentityCosmeticRuntime;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InGameHud.class)
abstract class CosmeticHudMixin {
    @ModifyExpressionValue(method = "renderOverlayMessage", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/hud/InGameHud;overlayMessage:Lnet/minecraft/text/Text;", opcode = org.objectweb.asm.Opcodes.GETFIELD))
    private Text cinder$actionBarAlias(Text original) {
        if (original == null) return null;
        return IdentityCosmeticRuntime.identifiedName(original.getString(), original, IdentityCosmeticRuntime.Context.Hud);
    }

    @ModifyExpressionValue(method = "method_55439", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/scoreboard/ScoreboardEntry;name()Lnet/minecraft/text/Text;"))
    private Text cinder$scoreboardAlias(Text original, @Local(argsOnly = true) ScoreboardEntry row) {
        return IdentityCosmeticRuntime.identifiedName(row.owner(), original, IdentityCosmeticRuntime.Context.Scoreboard);
    }
}
