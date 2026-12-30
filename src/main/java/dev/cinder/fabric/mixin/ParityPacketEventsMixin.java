package dev.cinder.fabric.mixin;
import dev.cinder.basefinding.parity.compat.LegacyBridge;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ParityPacketEventsMixin {
    @Inject(method="onGameJoin", at=@At("TAIL"), require=0)
    private void cinder$join(GameJoinS2CPacket p, CallbackInfo ci) { LegacyBridge.appliedPacket(p); }
    @Inject(method="onChunkData", at=@At("TAIL"), require=0)
    private void cinder$chunk(ChunkDataS2CPacket p, CallbackInfo ci) { LegacyBridge.appliedPacket(p); }
    @Inject(method="onBlockUpdate", at=@At("TAIL"), require=0)
    private void cinder$block(BlockUpdateS2CPacket p, CallbackInfo ci) { LegacyBridge.appliedPacket(p); }
    @Inject(method="onChunkDeltaUpdate", at=@At("TAIL"), require=0)
    private void cinder$delta(ChunkDeltaUpdateS2CPacket p, CallbackInfo ci) { LegacyBridge.appliedPacket(p); }
    @Inject(method="onLightUpdate", at=@At("TAIL"), require=0)
    private void cinder$light(LightUpdateS2CPacket p, CallbackInfo ci) { LegacyBridge.appliedPacket(p); }
    @Inject(method="onEntitySpawn", at=@At("TAIL"), require=0)
    private void cinder$entity(EntitySpawnS2CPacket p, CallbackInfo ci) { LegacyBridge.appliedPacket(p); }
    @Inject(method="onBlockEvent", at=@At("TAIL"), require=0)
    private void cinder$event(BlockEventS2CPacket p, CallbackInfo ci) { LegacyBridge.appliedPacket(p); }
    @Inject(method="onPlaySound", at=@At("TAIL"), require=0)
    private void cinder$sound(PlaySoundS2CPacket p, CallbackInfo ci) { LegacyBridge.appliedPacket(p); }

    @Inject(method="onEntityVelocityUpdate", at=@At("TAIL"), require=0)
    private void cinder$velocity(EntityVelocityUpdateS2CPacket p, CallbackInfo ci) { LegacyBridge.appliedPacket(p); }
}
