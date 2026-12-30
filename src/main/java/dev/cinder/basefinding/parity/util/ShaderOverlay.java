package dev.cinder.basefinding.parity.util;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.fabricmc.loader.api.FabricLoader;
import com.mojang.blaze3d.systems.ProjectionType;
import net.minecraft.client.render.RawProjectionMatrix;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.render.gizmo.GizmoDrawerImpl;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import net.minecraft.world.debug.gizmo.GizmoCollectorImpl;
import net.minecraft.util.Util;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.world.debug.gizmo.GizmoDrawing.CollectorScope;
import net.minecraft.world.debug.gizmo.GizmoCollectorImpl.Entry;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;

public final class ShaderOverlay {
   private static final MethodHandle SHADER_PACK_IN_USE = irisProbe();
   private static final GizmoCollectorImpl COLLECTOR = new GizmoCollectorImpl();
   private static RawProjectionMatrix projectionBuffer;
   private static com.mojang.blaze3d.textures.GpuTexture privateDepth;
   private static com.mojang.blaze3d.textures.GpuTextureView privateDepthView;
   private static boolean depthWarning;

   private static void releaseDepth() {
      var view = privateDepthView; privateDepthView = null;
      var texture = privateDepth; privateDepth = null;
      try { if (view != null) view.close(); }
      finally { if (texture != null) texture.close(); }
   }
   public static void close() {
      COLLECTOR.extractGizmos();
      try { releaseDepth(); }
      finally {
         var projection = projectionBuffer; projectionBuffer = null;
         if (projection != null) projection.close();
         depthWarning = false;
      }
   }
   private static boolean prepareDepth(net.minecraft.client.gl.Framebuffer main, boolean preserveScene) {
      var depth = main.getDepthAttachment();
      var color = main.getColorAttachmentView();
      if (depth == null || depth.isClosed() || color == null || color.isClosed()
            || RenderSystem.outputDepthTextureOverride != null || RenderSystem.outputColorTextureOverride != null
            || !depth.getFormat().hasDepthAspect()
            || depth.getWidth(0) != color.getWidth(0) || depth.getHeight(0) != color.getHeight(0)
            || preserveScene && (depth.usage() & com.mojang.blaze3d.textures.GpuTexture.USAGE_COPY_SRC) == 0) return false;
      int width = depth.getWidth(0), height = depth.getHeight(0);
      if (privateDepth == null || privateDepth.isClosed() || privateDepthView == null || privateDepthView.isClosed()
            || privateDepth.getWidth(0) != width || privateDepth.getHeight(0) != height || privateDepth.getFormat() != depth.getFormat()) {
         releaseDepth();
         try {
            privateDepth = RenderSystem.getDevice().createTexture("Cinder overlay isolated depth",
                com.mojang.blaze3d.textures.GpuTexture.USAGE_COPY_DST | com.mojang.blaze3d.textures.GpuTexture.USAGE_RENDER_ATTACHMENT,
                depth.getFormat(), width, height, 1, 1);
            privateDepthView = RenderSystem.getDevice().createTextureView(privateDepth);
         } catch (RuntimeException | Error failure) { releaseDepth(); throw failure; }
      }
      var encoder = RenderSystem.getDevice().createCommandEncoder();
      if (preserveScene) encoder.copyTextureToTexture(depth, privateDepth, 0, 0, 0, 0, 0, width, height);
      else encoder.clearDepthTexture(privateDepth, 1.0);
      return true;
   }

   private static void drawIsolated(GizmoDrawerImpl drawer, MatrixStack pose,
         CameraRenderState state, Matrix4f view, GpuBufferSlice fog, boolean preserveScene, MinecraftClient mc) {
      if (drawer.isEmpty()) return;
      // Use private vertex consumers; never flush shared entity buffers under the override.
      var previousDepth = RenderSystem.outputDepthTextureOverride;
      try {
         if (!prepareDepth(mc.getFramebuffer(), preserveScene)) {
            if (!depthWarning) dev.cinder.basefinding.parity.compat.ParityHost.LOG.warn("Cinder overlay skipped: external or unsupported depth target");
            depthWarning = true;
            return;
         }
      } catch (RuntimeException failure) {
         if (!depthWarning) dev.cinder.basefinding.parity.compat.ParityHost.LOG.warn("Cinder overlay private depth unavailable", failure);
         depthWarning = true;
         return;
      }
      RenderSystem.outputDepthTextureOverride = privateDepthView;
      try (BufferAllocator allocator = new BufferAllocator(65536)) {
         var buffers = VertexConsumerProvider.immediate(allocator);
         RenderSystem.setShaderFog(fog);
         drawer.draw(pose, buffers, state, view);
         buffers.draw();
      } catch (RuntimeException failure) {
         if (!depthWarning) dev.cinder.basefinding.parity.compat.ParityHost.LOG.warn("Cinder isolated overlay draw failed", failure);
         depthWarning = true;
      } finally {
         RenderSystem.outputDepthTextureOverride = previousDepth;
      }
   }

   private ShaderOverlay() {
   }

   private static MethodHandle irisProbe() {
      if (!FabricLoader.getInstance().isModLoaded("iris")) {
         return null;
      }

      try {
         Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
         Object instance = api.getMethod("getInstance").invoke(null);
         return MethodHandles.publicLookup().findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(instance);
      } catch (RuntimeException | LinkageError | ReflectiveOperationException var2) {
         return null;
      }
   }

   public static boolean shaderPackInUse() {
      if (SHADER_PACK_IN_USE == null) {
         return false;
      }

      try {
         return (boolean)SHADER_PACK_IN_USE.invokeExact();
      } catch (Throwable var1) {
         return false;
      }
   }

   public static CollectorScope capture() {
      if (!shaderPackInUse()) {
         return null;
      }

      if (pending()) {
         COLLECTOR.extractGizmos();
      }

      return GizmoDrawing.using(COLLECTOR);
   }

   public static boolean pending() {
      return !COLLECTOR.getGizmos().isEmpty();
   }

   public static void render(Camera camera, Matrix4f viewRotation, Matrix4f projection, GpuBufferSlice fog, GpuBufferSlice onTopFog) {
      if (pending()) {
         GizmoDrawerImpl standard = new GizmoDrawerImpl();
         GizmoDrawerImpl onTop = new GizmoDrawerImpl();
         long now = Util.getMeasuringTimeMs();

         for (Entry instance : COLLECTOR.extractGizmos()) {
            instance.getGizmo().draw(instance.ignoresOcclusion() ? onTop : standard, instance.getOpacity(now));
         }

         if (!standard.isEmpty() || !onTop.isEmpty()) {
            CameraRenderState state = new CameraRenderState();
            state.initialized = camera.isReady();
            state.pos = camera.getCameraPos();
            state.blockPos = camera.getBlockPos();
            state.orientation = new Quaternionf(camera.getRotation());
            MinecraftClient mc = MinecraftClient.getInstance();
            if (projectionBuffer == null) {
               projectionBuffer = new RawProjectionMatrix("Cinder Client Base Finding overlay");
            }

            MatrixStack poseStack = new MatrixStack();
            Matrix4fStack modelView = RenderSystem.getModelViewStack();
            GpuBufferSlice previousFog = RenderSystem.getShaderFog();
            RenderSystem.backupProjectionMatrix();
            boolean pushed = false;
            try {
               RenderSystem.setProjectionMatrix(projectionBuffer.set(projection), ProjectionType.PERSPECTIVE);
               modelView.pushMatrix();
               pushed = true;
               modelView.mul(viewRotation);
               drawIsolated(standard, poseStack, state, viewRotation, fog, true, mc);
               drawIsolated(onTop, poseStack, state, viewRotation, onTopFog, false, mc);
            } finally {
               try { if (pushed) modelView.popMatrix(); }
               finally {
                  try { RenderSystem.restoreProjectionMatrix(); }
                  finally { RenderSystem.setShaderFog(previousFog); }
               }
            }
         }
      }
   }
}
