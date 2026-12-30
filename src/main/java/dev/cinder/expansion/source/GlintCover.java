/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.expansion.source;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.cinder.expansion.ExpansionBridge;
import dev.cinder.expansion.source.CustomGlint;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.LayeringTransform;
import net.minecraft.client.render.OutputTarget;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.TextureTransform;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.item.ItemRenderer;

public final class GlintCover {
   private static final int ARMOR = 0;
   private static final int GLINT = 1;
   private static final int TRANSLUCENT = 2;
   private static final int ENTITY = 3;
   private static final int FULL = 4;
   private static RenderLayer[] cover;
       private static RenderPipeline coverNormal, coverFull;
   private static final Map<GlintType, RenderLayer[]> SHADERS = new EnumMap<>(GlintType.class);
   private static final Map<GlintType, RenderPipeline> PIPELINES = new EnumMap<>(GlintType.class);
   private static final Map<GlintType, RenderPipeline> FULL_PIPELINES = new EnumMap<>(GlintType.class);
   private static final Map<GlintType, Boolean> VALID = new EnumMap<>(GlintType.class);
   private static final Map<RenderPipeline, Boolean> COMPILED = new IdentityHashMap<>();

   public static void invalidateValidation() { VALID.clear(); COMPILED.clear(); }

   private GlintCover() {
   }

   private static CustomGlint module() {
      return ExpansionBridge.get(CustomGlint.class);
   }

   private static boolean active() {
      CustomGlint module = module();
      return module != null && module.isActive() && GlintManager.current() != GlintType.VANILLA;
   }

   private static RenderLayer[] layers(RenderPipeline pipeline, RenderPipeline full, String name, boolean textured) {
      RenderLayer[] layers = new RenderLayer[8];
      fill(layers, 0, pipeline, name, textured);
      fill(layers, 4, full, name + "_full", textured);
      return layers;
   }

   private static void fill(RenderLayer[] layers, int offset, RenderPipeline pipeline, String name, boolean textured) {
      Identifier itemTexture = textured ? GlintManager.TEXTURE_ID : ItemRenderer.ITEM_ENCHANTMENT_GLINT;
      Identifier armorTexture = textured ? GlintManager.TEXTURE_ID : ItemRenderer.ENTITY_ENCHANTMENT_GLINT;
      layers[offset + 2] = RenderLayer.of(
         name + "_translucent",
         RenderSetup.builder(pipeline)
            .texture("Sampler0", itemTexture)
            .textureTransform(TextureTransform.GLINT_TEXTURING)
            .outputTarget(OutputTarget.ITEM_ENTITY_TARGET)
            .build()
      );
      layers[offset + 3] = RenderLayer.of(
         name + "_entity",
         RenderSetup.builder(pipeline).texture("Sampler0", itemTexture).textureTransform(TextureTransform.ENTITY_GLINT_TEXTURING).build()
      );
      layers[offset + 0] = RenderLayer.of(
         name + "_armor_entity",
         RenderSetup.builder(pipeline)
            .texture("Sampler0", armorTexture)
            .textureTransform(TextureTransform.ARMOR_ENTITY_GLINT_TEXTURING)
            .layeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
            .build()
      );
      layers[offset + 1] = RenderLayer.of(
         name, RenderSetup.builder(pipeline).texture("Sampler0", itemTexture).textureTransform(TextureTransform.GLINT_TEXTURING).build()
      );
   }

   private static Builder base(String location, Identifier vertex, Identifier fragment, BlendFunction blend) {
      return RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.FOG_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.of("cinder", location))
         .withVertexShader(vertex)
         .withFragmentShader(fragment)
         .withSampler("Sampler0")
         .withDepthWrite(false)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.EQUAL_DEPTH_TEST)
         .withBlend(blend)
         .withVertexFormat(VertexFormats.POSITION_TEXTURE, DrawMode.QUADS);
   }

   private static void create() {
      if (cover == null) {
         Identifier glintVertex = Identifier.ofVanilla("core/glint");
         Identifier coverFragment = Identifier.of("cinder", "core/glint_cover");
                   coverNormal = base("pipeline/glint_cover", glintVertex, coverFragment, BlendFunction.TRANSLUCENT).build();
         coverFull = base("pipeline/glint_cover_full", glintVertex, coverFragment, BlendFunction.TRANSLUCENT).withShaderDefine("FULL_COVER").build();
                   cover = layers(coverNormal, coverFull, "cinder_beta4_glint", true);

         for (GlintType type : GlintType.values()) {
            String shader = type.shader();
            if (shader != null) {
               Identifier fxVertex = Identifier.of("cinder", "core/glintfx");
               Identifier fxFragment = Identifier.of("cinder", "core/glintfx_" + shader);
               RenderPipeline fx = base("pipeline/glintfx_" + shader, fxVertex, fxFragment, BlendFunction.GLINT).build();
               RenderPipeline fxFull = base("pipeline/glintfx_full_" + shader, fxVertex, fxFragment, BlendFunction.TRANSLUCENT)
                  .withShaderDefine("FULL_COVER")
                  .build();
               PIPELINES.put(type, fx);
               FULL_PIPELINES.put(type, fxFull);
               SHADERS.put(type, layers(fx, fxFull, "cinder_beta4_glintfx_" + shader, false));
            }
         }
      }
   }

   public static List<RenderLayer> layers() {
      create();
      List<RenderLayer> all = new ArrayList<>(List.of(cover));

      for (RenderLayer[] set : SHADERS.values()) {
         all.addAll(List.of(set));
      }

      return all;
   }

   private static RenderLayer pick(int index, boolean full) {
      if (!active()) {
         return null;
      } else {
         create();
         GlintType type = GlintManager.current();
         if (type.shader() == null) {
                         if (full && compiles(coverFull)) return cover[4 + index];
             return compiles(coverNormal) ? cover[index] : null;
         } else {
            RenderLayer[] set = SHADERS.get(type);
            if (set != null && valid(type)) {
               return full && compiles(FULL_PIPELINES.get(type)) ? set[4 + index] : set[index];
            } else {
               return null;
            }
         }
      }
   }

   private static boolean fullItems() {
      CustomGlint module = module();
      return module != null && module.fullItemCover.get();
   }

   private static boolean compiles(RenderPipeline pipeline) {
      Boolean known = COMPILED.get(pipeline);
      if (known != null) {
         return known;
      }

      boolean ok;
      try {
         ok = RenderSystem.getDevice().precompilePipeline(pipeline).isValid();
      } catch (RuntimeException e) {
         ok = false;
      }

      if (!ok) {
         ExpansionBridge.LOG.error("Glint pipeline {} failed to compile, using an available fallback", pipeline.getLocation());
      }

      COMPILED.put(pipeline, ok);
      return ok;
   }

   private static boolean valid(GlintType type) {
      Boolean known = VALID.get(type);
      if (known != null) {
         return known;
      }

      boolean ok;
      try {
         ok = RenderSystem.getDevice().precompilePipeline(PIPELINES.get(type)).isValid();
      } catch (RuntimeException e) {
         ok = false;
      }

      if (!ok) {
         ExpansionBridge.LOG.error("Glint shader '{}' failed to compile, falling back to the vanilla glint", type.shader());
      }

      VALID.put(type, ok);
      return ok;
   }

   public static RenderLayer glint() {
      return pick(1, fullItems());
   }

   public static RenderLayer translucent() {
      return pick(2, fullItems());
   }

   public static RenderLayer entity() {
      return pick(3, fullItems());
   }

   public static RenderLayer armor() {
      CustomGlint module = module();
      return pick(0, module != null && module.fullArmorCover.get());
   }
}
