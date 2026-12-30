package dev.cinder.fabric.mixin;

import dev.cinder.basefinding.cave.CaveSus;
import net.minecraft.network.packet.s2c.play.BlockBreakingProgressS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds Cave Sus with heard sounds, world events and break progress. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class CaveSusPacketMixin {
    @org.spongepowered.asm.mixin.Unique
    private long cinder$lastSusWarning;

    @org.spongepowered.asm.mixin.Unique
    private void cinder$warnSus(RuntimeException failure) {
        long now = System.nanoTime();
        if (cinder$lastSusWarning == 0 || now - cinder$lastSusWarning >= 30_000_000_000L) {
            cinder$lastSusWarning = now;
            org.slf4j.LoggerFactory.getLogger("Cinder").warn("Cave Sus event skipped", failure);
        }
    }

    @Inject(method = "onPlaySound", at = @At("TAIL"), require = 0)
    private void cinder$susSound(PlaySoundS2CPacket packet, CallbackInfo ci) {
        try {
            CaveSus.onSound(packet);
        } catch (RuntimeException failure) {
            cinder$warnSus(failure);
        }
    }

    @Inject(method = "onWorldEvent", at = @At("TAIL"), require = 0)
    private void cinder$susWorldEvent(WorldEventS2CPacket packet, CallbackInfo ci) {
        try {
            CaveSus.onLevelEvent(packet.getEventId(), packet.getPos(), packet.getData());
        } catch (RuntimeException failure) {
            cinder$warnSus(failure);
        }
    }

    @Inject(method = "onBlockBreakingProgress", at = @At("TAIL"), require = 0)
    private void cinder$susBreaking(BlockBreakingProgressS2CPacket packet, CallbackInfo ci) {
        try {
            CaveSus.onBreakProgress(packet.getPos(), packet.getProgress());
        } catch (RuntimeException failure) {
            cinder$warnSus(failure);
        }
    }
}
