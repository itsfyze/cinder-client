/* Entity mask command replay adapted from Meteor Client WorldRendererMixin and EntityShader.
 * Copyright (c) Meteor Development. GPL-3.0.
 * Commit 48030717dc0d4898a195a713fb048bf597fc5b54.
 */
package dev.cinder.fabric.effects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;

public final class EspShaderMaskRenderer implements AutoCloseable {
    private final EspMaskFramebuffer target = new EspMaskFramebuffer();
    private final EspOutlineRenderCommandQueue queue = new EspOutlineRenderCommandQueue();
    private final CustomOutlineVertexConsumerProvider outline = new CustomOutlineVertexConsumerProvider();
    private final RenderDispatcher dispatcher;
    private Framebuffer framebuffer;
    private boolean hasCommands;
    public EspShaderMaskRenderer(MinecraftClient client) {
        dispatcher = new RenderDispatcher(queue, client.getBlockRenderManager(),
            new WrapperImmediateVertexConsumerProvider(() -> outline), client.getAtlasManager(),
            NoopOutlineVertexConsumerProvider.INSTANCE, NoopImmediateVertexConsumerProvider.INSTANCE, client.textRenderer);
    }
    public void begin(int width, int height) {
        framebuffer = target.ensureSize(width, height);
        target.clear();
        hasCommands = false;
    }
    @SuppressWarnings({"rawtypes", "unchecked"})
    public int enqueue(WorldRenderState worldState, MatrixStack matrices) {
        var client = MinecraftClient.getInstance();
        var esp = FabricVisualRuntime.espModule();
        if (client.world == null || client.player == null || esp == null) return 0;
        int count = 0;
        for (var state : worldState.entityRenderStates) {
            var entity = ((EspEntityRenderState) state).cinder$entity();
            if (!(entity instanceof PlayerEntity player) || entity == client.player || entity.isRemoved() ||
                (!esp.invisible && player.isInvisible() && !player.isGlowing()) ||
                entity.squaredDistanceTo(client.player) > Math.pow(Math.clamp(esp.distance, 1, 224), 2)) continue;
            queue.setColor(esp.colorFor(player) | 0xFF000000);
            var renderer = client.getEntityRenderDispatcher().getRenderer(state);
            var offset = renderer.getPositionOffset(state);
            var camera = worldState.cameraRenderState.pos;
            matrices.push();
            try {
                matrices.translate(state.x - camera.x + offset.x, state.y - camera.y + offset.y, state.z - camera.z + offset.z);
                renderer.render(state, matrices, queue, worldState.cameraRenderState);
            } finally { matrices.pop(); }
            count++;
        }
        if (count != 0) { dispatcher.render(); queue.onNextFrame(); hasCommands = true; }
        return count;
    }
    public void submit() { if (hasCommands) outline.draw(); }
    public Framebuffer framebuffer() { return framebuffer; }
    public boolean hasCommands() { return hasCommands; }
    @Override public void close() { dispatcher.close(); queue.clear(); outline.close(); target.close(); framebuffer = null; hasCommands = false; }
}
