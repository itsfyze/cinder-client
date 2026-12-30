package dev.cinder.fabric.mixin;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.gen.Accessor;
import net.minecraft.client.render.fog.FogRenderer;
@Mixin(GameRenderer.class)
public interface ParityGameRendererAccessor {
    @Accessor("fogRenderer") FogRenderer cinder$parityFogRenderer();
    @Invoker("getFov") float cinder$parityFov(Camera camera, float partialTick, boolean changingFov);
}