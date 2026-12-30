package dev.cinder.dropdown.client.render;

import java.io.InputStream;
import org.slf4j.LoggerFactory;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.nanovg.NSVGImage;
import org.lwjgl.nanovg.NanoSVG;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;


public final class IconCache {
  public static final int count = 96;
  public static final Map<String, Integer> map = new HashMap<>();

  public static int get(String text) {
    return (java.lang.Integer)
        (map.computeIfAbsent(
            "svg:" + text,
            value -> {
              return computeInt2("assets/cinder/dropdown/icons/" + text + ".svg");
            }));
  }

  public static int getPng(String text) {
    return (java.lang.Integer)
        (map.computeIfAbsent(
            "png:" + text,
            value -> {
              return computeInt("assets/cinder/dropdown/icons/" + text + ".png");
            }));
  }

  public static byte[] getByteValueArray(String text) {
    try (InputStream resourceAsStream =
        IconCache.class.getClassLoader().getResourceAsStream(text)) {
      if (resourceAsStream == null) {
        LoggerFactory.getLogger("Cinder").warn("Icon resource missing: {}", text);
        return null;
      } else {
        return resourceAsStream.readAllBytes();
      }
    } catch (Exception failure) {
      LoggerFactory.getLogger("Cinder").error("Failed to read icon {}", text, failure);
      return null;
    }
  }

  public static int computeInt(String text) {
    byte[] bytes = getByteValueArray(text);
    if (bytes == null) {
      return -1;
    }

    ByteBuffer byteBuffer = MemoryUtil.memAlloc(bytes.length);

    try (MemoryStack memoryStack = MemoryStack.stackPush()) {
      byteBuffer.put(bytes).flip();
      IntBuffer intBuffer = memoryStack.mallocInt(1);
      IntBuffer intBuffer2 = memoryStack.mallocInt(1);
      IntBuffer intBuffer3 = memoryStack.mallocInt(1);
      STBImage.stbi_set_flip_vertically_on_load(false);
      ByteBuffer data =
          STBImage.stbi_load_from_memory(byteBuffer, intBuffer, intBuffer2, intBuffer3, 4);
      if (data != null) {
        try {
          return NanoVG.nvgCreateImageRGBA(
              FontManager.getFontManager().getTimestamp(),
              intBuffer.get(0),
              intBuffer2.get(0),
              0,
              data);
        } finally {
          STBImage.stbi_image_free(data);
        }
      }

      LoggerFactory.getLogger("Cinder").warn("STB rejected {}: {}", text, STBImage.stbi_failure_reason());
    } finally {
      MemoryUtil.memFree(byteBuffer);
    }

    return -1;
  }

  public static int computeInt2(String text) {
    byte[] bytes = getByteValueArray(text);
    if (bytes == null) {
      return -1;
    }

    String text2 = new String(bytes, StandardCharsets.UTF_8);
    text2 =
        text2
            .replaceAll("#[0-9a-fA-F]{6}", "#ffffff")
            .replaceAll("#[0-9a-fA-F]{3}\\b", "#fff")
            .replace("currentColor", "#ffffff")
            .replace("\"black\"", "\"white\"");
    ByteBuffer input = MemoryUtil.memUTF8(text2, true);
    ByteBuffer dst = null;
    NSVGImage image = null;
    long rasterizer = 0L;
    try (MemoryStack stack = MemoryStack.stackPush()) {
      image = NanoSVG.nsvgParse(input, stack.ASCII("px"), 96.0F);
      if (image == null) return -1;
      rasterizer = NanoSVG.nsvgCreateRasterizer();
      float extent = Math.max(image.width(), image.height());
      if (rasterizer == 0L || !(extent > 0)) return -1;
      dst = MemoryUtil.memAlloc(96 * 96 * 4);
      NanoSVG.nsvgRasterize(rasterizer, image, 0, 0, 96.0F / extent, dst, 96, 96, 384);
      return NanoVG.nvgCreateImageRGBA(FontManager.getFontManager().getTimestamp(), 96, 96, 0, dst);
    } catch (RuntimeException failure) {
      LoggerFactory.getLogger("Cinder").warn("Could not rasterize icon {}", text, failure);
      return -1;
    } finally {
      if (dst != null) MemoryUtil.memFree(dst);
      if (rasterizer != 0L) NanoSVG.nsvgDeleteRasterizer(rasterizer);
      if (image != null) NanoSVG.nsvgDelete(image);
      MemoryUtil.memFree(input);
    }
  }
}
