package dev.cinder.fabric.window;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Sets the real Windows taskbar/window icon, independently of fabric.mod.json.
 * Invoked on Minecraft's window thread after vanilla's setIcon call.
 */
public final class CinderWindowIcon {
    private static final Logger LOG = dev.cinder.fabric.CinderLog.logger();
    private static final int[] SIZES = { 16, 32, 48, 64, 128, 256 };

    private CinderWindowIcon() {}

    public static void apply(long window) {
        if (window == 0L || GLFW.glfwGetPlatform() != GLFW.GLFW_PLATFORM_WIN32) return;
        List<ByteBuffer> decoded = new ArrayList<>(SIZES.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            GLFWImage.Buffer icons = GLFWImage.malloc(SIZES.length, stack);
            int count = 0;
            for (int size : SIZES) {
                ByteBuffer rgba = decode("/assets/cinder/branding/window/icon_" + size + ".png", size, stack);
                if (rgba == null) continue;
                decoded.add(rgba);
                icons.position(count++);
                icons.width(size).height(size).pixels(rgba);
            }
            if (count == 0) {
                LOG.warn("Cinder Windows icon not applied: no usable window icon resources");
                return;
            }
            icons.position(0);
            icons.limit(count);
            GLFW.glfwSetWindowIcon(window, icons);
            LOG.info("Applied Cinder flame to Windows Minecraft window ({} icon sizes)", count);
        } catch (RuntimeException error) {
            LOG.warn("Failed to apply Cinder Windows icon", error);
        } finally {
            for (ByteBuffer image : decoded) STBImage.stbi_image_free(image);
        }
    }

    private static ByteBuffer decode(String resource, int expectedSize, MemoryStack stack) {
        try (InputStream in = CinderWindowIcon.class.getResourceAsStream(resource)) {
            if (in == null) {
                LOG.warn("Missing icon {}", resource);
                return null;
            }
            byte[] bytes = in.readAllBytes();
            ByteBuffer encoded = MemoryUtil.memAlloc(bytes.length);
            try {
                encoded.put(bytes).flip();
                IntBuffer width = stack.mallocInt(1);
                IntBuffer height = stack.mallocInt(1);
                IntBuffer channels = stack.mallocInt(1);
                ByteBuffer rgba = STBImage.stbi_load_from_memory(encoded, width, height, channels, 4);
                if (rgba == null) {
                    LOG.warn("Decode failed for {}: {}", resource, STBImage.stbi_failure_reason());
                    return null;
                }
                if (width.get(0) != expectedSize || height.get(0) != expectedSize) {
                    STBImage.stbi_image_free(rgba);
                    LOG.warn("Incorrect dimensions for {}", resource);
                    return null;
                }
                return rgba;
            } finally {
                MemoryUtil.memFree(encoded);
            }
        } catch (java.io.IOException | RuntimeException e) {
            LOG.warn("Could not load Cinder icon {}", resource, e);
            return null;
        }
    }
}
