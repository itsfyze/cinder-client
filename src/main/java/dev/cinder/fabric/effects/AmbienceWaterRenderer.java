package dev.cinder.fabric.effects;

import dev.cinder.visuals.AmbienceModule;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;

public final class AmbienceWaterRenderer {
    private static final int BIOME_TINT = -1;

    // Chunk meshes are built off-thread. Only publish the resolved color.
    private record Material(int tint, int alpha) {}
    private static final Material VANILLA = new Material(BIOME_TINT, 255);
    private static volatile Material material = VANILLA;
    private static boolean registered;

    private AmbienceWaterRenderer() {}

    public static void register() {
        var registry = FluidRenderHandlerRegistry.INSTANCE;
        if (registered || registry.getOverride(Fluids.WATER) != null ||
                registry.getOverride(Fluids.FLOWING_WATER) != null) return;

        var original = registry.get(Fluids.WATER);
        if (original == null || original != registry.get(Fluids.FLOWING_WATER)) return;

        registry.register(Fluids.WATER, Fluids.FLOWING_WATER, new FluidRenderHandler() {
            @Override
            public Sprite[] getFluidSprites(BlockRenderView world, BlockPos pos, FluidState state) {
                return original.getFluidSprites(world, pos, state);
            }

            @Override
            public int getFluidColor(BlockRenderView world, BlockPos pos, FluidState state) {
                int activeTint = material.tint();
                return activeTint == BIOME_TINT ? original.getFluidColor(world, pos, state) : activeTint;
            }

            @Override
            public void reloadTextures(SpriteAtlasTexture atlas) {
                original.reloadTextures(atlas);
            }
        });
        registered = true;
    }

    public static boolean update(AmbienceModule settings) {
        Material next = VANILLA;
        if (settings != null && settings.water) {
            int color = settings.waterColor == BIOME_TINT ? BIOME_TINT : settings.waterColor & 0xffffff;
            next = new Material(color, Math.round(Math.clamp(settings.waterOpacity, 0f, 1f) * 255));
        }
        if (material.equals(next)) return false;
        material = next;
        return true;
    }

    public static int sodiumColor(FluidState fluid, int argb) {
        if (!fluid.isIn(FluidTags.WATER)) return argb;
        Material active = material;
        if (active == VANILLA) return argb;
        int rgb = active.tint() == BIOME_TINT ? argb & 0xffffff : active.tint();
        return active.alpha() << 24 | rgb;
    }

    public static int alpha(FluidState fluid) {
        return fluid.isIn(FluidTags.WATER) ? material.alpha() : 255;
    }
}
