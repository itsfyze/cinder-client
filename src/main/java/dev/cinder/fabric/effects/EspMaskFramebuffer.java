/* Framebuffer management adapted from Meteor Client PostProcessShader.
 * Copyright (c) Meteor Development. GPL-3.0.
 * Upstream commit 48030717dc0d4898a195a713fb048bf597fc5b54.
 */
package dev.cinder.fabric.effects;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;

/** Render-thread-owned mask target for the future entity outline pass. */
public final class EspMaskFramebuffer implements AutoCloseable {
    private SimpleFramebuffer framebuffer;
    private int width;
    private int height;

    public Framebuffer ensureSize(int width, int height) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Invalid framebuffer dimensions");
        if (framebuffer == null) {
            framebuffer = new SimpleFramebuffer("Cinder ESP entity mask", width, height, true);
            this.width = width;
            this.height = height;
        } else if (this.width != width || this.height != height) {
            framebuffer.resize(width, height);
            this.width = width;
            this.height = height;
        }
        return framebuffer;
    }

    public void clear() {
        if (framebuffer == null) throw new IllegalStateException("Framebuffer not created");
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
            framebuffer.getColorAttachment(), 0, framebuffer.getDepthAttachment(), 1.0);
    }

    @Override public void close() {
        if (framebuffer != null) {
            framebuffer.delete();
            framebuffer = null;
        }
        width = height = 0;
    }
}
