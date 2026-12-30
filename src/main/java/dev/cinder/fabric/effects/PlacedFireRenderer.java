package dev.cinder.fabric.effects;

import dev.cinder.visuals.FireModule;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.Atlases;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.function.Predicate;

final class PlacedFireRenderer {
    private static final Identifier[] VANILLA = {
            Identifier.ofVanilla("block/fire_0"), Identifier.ofVanilla("block/fire_1"),
            Identifier.ofVanilla("block/soul_fire_0"), Identifier.ofVanilla("block/soul_fire_1")
    };
    private static final Identifier FIRST = Identifier.of("cinder", "block/placed_fire_0");
    private static final Identifier SECOND = Identifier.of("cinder", "block/placed_fire_1");

    private record Material(float height, int argb, FireModule.Mode mode) {}
    private static volatile Material material;

    private PlacedFireRenderer() {}

    static void register() {
        ModelLoadingPlugin.register(context -> context.modifyBlockModelAfterBake().register((model, bake) ->
                bake.state().getBlock() instanceof AbstractFireBlock ? new FireModel(model) : model));
    }

    static boolean update(FireModule fire) {
        Material next = null;
        if (fire != null) {
            int alpha = Math.round(Math.clamp(fire.opacity, 0f, 1f) * (fire.customColor >>> 24));
            next = new Material(Math.clamp(fire.height / .54f, .2f, 2f), alpha << 24 | fire.customColor & 0xffffff, fire.mode);
        }
        if (java.util.Objects.equals(material, next)) return false;
        material = next;
        return true;
    }

    private static boolean contains(Sprite sprite, float u, float v) {
        return u >= sprite.getMinU() && u <= sprite.getMaxU()
                && v >= sprite.getMinV() && v <= sprite.getMaxV();
    }

    private static final class FireModel extends WrapperBlockStateModel {
        private FireModel(BlockStateModel wrapped) {
            super(wrapped);
        }

        @Override
        public void emitQuads(QuadEmitter emitter, BlockRenderView world, BlockPos pos, BlockState state,
                              Random random, Predicate<Direction> cullTest) {
            Material active = material;
            if (active == null) {
                super.emitQuads(emitter, world, pos, state, random, cullTest);
                return;
            }
            if (active.argb() >>> 24 == 0) return;
            var atlas = MinecraftClient.getInstance().getAtlasManager().getAtlasTexture(Atlases.BLOCKS);
            boolean soul = state.isOf(Blocks.SOUL_FIRE);
            Sprite baseFirst = atlas.getSprite(VANILLA[soul ? 2 : 0]);
            Sprite baseSecond = atlas.getSprite(VANILLA[soul ? 3 : 1]);
            Sprite cinderFirst = atlas.getSprite(FIRST);
            Sprite cinderSecond = atlas.getSprite(SECOND);
            int color = active.argb();
            if ((color & 0xffffff) == 0xffffff) {
                int tint = soul ? 0x55dfff : active.mode() == FireModule.Mode.INFERNO ? 0xff780e : 0xffbb45;
                color = color & 0xff000000 | tint;
            }
            int tint = color;
            emitter.pushTransform(quad -> {
                float u = quad.u(0), v = quad.v(0);
                Sprite base = contains(baseFirst, u, v) ? baseFirst : contains(baseSecond, u, v) ? baseSecond : null;
                Sprite replacement = base == baseFirst ? cinderFirst : cinderSecond;
                quad.renderLayer(BlockRenderLayer.TRANSLUCENT);
                for (int i = 0; i < 4; i++) {
                    quad.pos(i, quad.x(i), quad.y(i) * active.height(), quad.z(i));
                    quad.color(i, net.minecraft.util.math.ColorHelper.mix(quad.color(i), tint));
                    if (base != null && replacement.getContents().getId().equals(base == baseFirst ? FIRST : SECOND)) {
                        float localU = (quad.u(i) - base.getMinU()) / (base.getMaxU() - base.getMinU());
                        float localV = (quad.v(i) - base.getMinV()) / (base.getMaxV() - base.getMinV());
                        quad.uv(i, replacement.getFrameU(localU), replacement.getFrameV(localV));
                    }
                }
                return true;
            });
            try {
                super.emitQuads(emitter, world, pos, state, random, cullTest);
            } finally {
                emitter.popTransform();
            }
        }
    }
}
