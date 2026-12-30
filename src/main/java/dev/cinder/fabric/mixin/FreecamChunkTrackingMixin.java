package dev.cinder.fabric.mixin;

import dev.cinder.visuals.FreecamChunkTracking;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientChunkManager.class)
abstract class FreecamChunkTrackingMixin implements FreecamChunkTracking {
    @Unique private int cinder$serverX;
    @Unique private int cinder$serverZ;
    @Unique private int cinder$serverDistance;
    @Unique private int cinder$currentX;
    @Unique private int cinder$currentZ;
    @Unique private int cinder$currentDistance;
    @Unique private boolean cinder$applying;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void cinder$initialDistance(ClientWorld world, int distance, CallbackInfo ci) {
        cinder$serverDistance = distance;
        cinder$currentDistance = distance;
    }

    @Inject(method = "setChunkMapCenter", at = @At("HEAD"))
    private void cinder$recordCenter(int x, int z, CallbackInfo ci) {
        cinder$currentX = x;
        cinder$currentZ = z;
        if (!cinder$applying) {
            cinder$serverX = x;
            cinder$serverZ = z;
        }
    }

    @Inject(method = "updateLoadDistance", at = @At("HEAD"))
    private void cinder$recordDistance(int distance, CallbackInfo ci) {
        if (!cinder$applying) {
            cinder$setTracking(cinder$serverX, cinder$serverZ, cinder$currentDistance);
            cinder$serverDistance = distance;
        }
        cinder$currentDistance = distance;
    }

    @Override
    public boolean cinder$follow(int cameraX, int cameraZ, int distance) {
        int serverDistance = Math.max(2, cinder$serverDistance);
        int localDistance = Math.max(serverDistance, Math.min(32, serverDistance + distance));
        // Keep the server's entire view square in the expanded cache.
        int shift = localDistance - serverDistance;
        int x = cinder$serverX + Math.clamp(cameraX - cinder$serverX, -shift, shift);
        int z = cinder$serverZ + Math.clamp(cameraZ - cinder$serverZ, -shift, shift);
        return cinder$setTracking(x, z, localDistance);
    }

    @Override public boolean cinder$applyDonorTracking(int x, int z, int distance) { return cinder$setTracking(x,z,distance); }
    @Override
    public boolean cinder$restoreTracking() {
        return cinder$setTracking(cinder$serverX, cinder$serverZ, cinder$serverDistance);
    }

    @Unique
    private boolean cinder$setTracking(int x, int z, int distance) {
        if (x == cinder$currentX && z == cinder$currentZ && distance == cinder$currentDistance) return false;
        var cache = (ClientChunkManager) (Object) this;
        cinder$applying = true;
        try {
            if (distance > cinder$currentDistance) cache.updateLoadDistance(distance);
            if (x != cinder$currentX || z != cinder$currentZ) cache.setChunkMapCenter(x, z);
            if (distance < cinder$currentDistance) cache.updateLoadDistance(distance);
        } finally {
            cinder$applying = false;
        }
        return true;
    }
}
