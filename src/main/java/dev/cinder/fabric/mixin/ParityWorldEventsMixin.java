package dev.cinder.fabric.mixin;
import com.llamalad7.mixinextras.sugar.Local;
import dev.cinder.basefinding.parity.compat.LegacyBridge;
import net.minecraft.client.render.Frustum;
import dev.cinder.basefinding.parity.util.ShaderOverlay;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.render.WorldRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
@Mixin(WorldRenderer.class)
public abstract class ParityWorldEventsMixin {
    @ModifyArg(method="render", at=@At(value="INVOKE", target="Lnet/minecraft/client/render/debug/DebugRenderer;render(Lnet/minecraft/client/render/Frustum;DDDF)V"), index=0, require=0)
    private Frustum cinder$parityFrame(Frustum frustum, @Local(argsOnly=true, ordinal=0) Matrix4f view,
                                       @Local(argsOnly=true, ordinal=1) Matrix4f projection) {
        try (var capture = ShaderOverlay.capture()) { LegacyBridge.worldFrame(view, projection, frustum); }
        return frustum;
    }

    @Inject(method="render", at=@At("TAIL"), require=0)
    private void cinder$parityAfterShaderPack(CallbackInfo ci,
            @Local(argsOnly=true) GpuBufferSlice fog,
            @Local(argsOnly=true) Camera camera,
            @Local(argsOnly=true, ordinal=0) Matrix4f view,
            @Local(argsOnly=true, ordinal=1) Matrix4f projection) {
        if (!ShaderOverlay.pending()) return;
        GpuBufferSlice onTopFog = camera.getSubmersionType() == CameraSubmersionType.NONE
            ? fog : ((ParityGameRendererAccessor)MinecraftClient.getInstance().gameRenderer)
                .cinder$parityFogRenderer().getFogBuffer(FogRenderer.FogType.NONE);
        ShaderOverlay.render(camera, view, projection, fog, onTopFog);
    }
}