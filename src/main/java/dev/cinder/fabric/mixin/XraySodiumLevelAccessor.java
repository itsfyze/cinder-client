package dev.cinder.fabric.mixin;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext", remap = false)
interface XraySodiumLevelAccessor {
    @Accessor(value = "level", remap = false)
    BlockRenderView cinder$getLevel();
}
