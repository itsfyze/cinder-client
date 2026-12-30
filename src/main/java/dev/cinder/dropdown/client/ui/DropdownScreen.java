package dev.cinder.dropdown.client.ui;

import dev.cinder.dropdown.client.module.DropdownRegistry;
import dev.cinder.dropdown.client.render.FontManager;
import dev.cinder.dropdown.client.OpenGlStateSnapshot;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.GlBackend;
import net.minecraft.client.texture.GlTexture;
import net.minecraft.client.MinecraftClient;
import java.util.function.Supplier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL33C;
import org.slf4j.LoggerFactory;

/** Cinder-backed direct port of the source client's floating-panel dropdown. */
public final class DropdownScreen extends Screen implements dev.cinder.fabric.ui.CinderOverlay {
  private final Screen parent;
  private final Supplier<Screen> classic;
  private final Supplier<Screen> configs;
  private final java.util.function.Function<Screen, Screen> hud;
  private final java.util.function.Function<Screen, Screen> theme;
  private final DropdownPanelMenu panelMenu = new DropdownPanelMenu();
  private ConfigsSource configsSource;
  private int renderMouseX;
  private int renderMouseY;

  public DropdownScreen(Screen parent) {
    this(parent, () -> parent, null, null, null);
  }

  public DropdownScreen(Screen parent, Supplier<Screen> classic) {
    this(parent, classic, null, null, null);
  }

  public DropdownScreen(Screen parent, Supplier<Screen> classic, Supplier<Screen> configs) {
    this(parent, classic, configs, null, null);
  }

  public DropdownScreen(Screen parent, Supplier<Screen> classic, Supplier<Screen> configs,
      java.util.function.Function<Screen, Screen> hud, java.util.function.Function<Screen, Screen> theme) {
    super(Text.literal("Cinder · Modules"));
    this.parent = parent;
    this.classic = classic;
    this.configs = configs;
    this.hud = hud;
    this.theme = theme;
    if (hud != null) panelMenu.setFooterAction(0, this::openHud);
    if (configs != null) panelMenu.setFooterAction(1, this::openConfigs);
    if (theme != null) panelMenu.setFooterAction(2, this::openTheme);
  }

  /** Opens the config manager over the game; the manager returns here through its back action. */
  private void openConfigs() {
    DropdownRegistry.save();
    if (configsSource != null) {
      panelMenu.openConfigs();
      return;
    }
    MinecraftClient.getInstance().setScreen(configs.get());
  }

  /** Supplies the profiles source so the Configs pill opens the native in-menu manager. */
  public void setConfigsSource(ConfigsSource source) {
    this.configsSource = source;
    panelMenu.setConfigsSource(source);
  }

  /** Opens the HUD editor with this dropdown as the return screen. */
  private void openHud() {
    DropdownRegistry.save();
    MinecraftClient.getInstance().setScreen(hud.apply(this));
  }

  /** Opens the theme picker with this dropdown as the return screen. */
  private void openTheme() {
    DropdownRegistry.save();
    MinecraftClient.getInstance().setScreen(theme.apply(this));
  }

  public Screen getScreen() { return parent; }
  @Override public boolean shouldPause() { return false; }

  public boolean capturesKeyboard() { return panelMenu.capturesInput() || panelMenu.searching(); }
  public boolean capturingBinding() { return panelMenu.capturesInput(); }

  private void renderNanoVG(int mouseX, int mouseY) {
    MinecraftClient mc = MinecraftClient.getInstance();
    if (mc == null || mc.getFramebuffer() == null) return;
    var target = mc.getFramebuffer();
    int pixelWidth = target.textureWidth;
    int pixelHeight = target.textureHeight;
    if (pixelWidth < 1 || pixelHeight < 1 || width < 1 || height < 1) return;
    try {
      OpenGlStateSnapshot state = OpenGlStateSnapshot.getOpenGlStateSnapshot();
      try {
        // Minecraft presents the game image after this hook. Framebuffer 0 is overwritten.
        if (!(target.getColorAttachment() instanceof GlTexture color)
            || !(RenderSystem.getDevice() instanceof GlBackend backend)) {
          throw new IllegalStateException("The dropdown needs an OpenGL game framebuffer");
        }
        int drawTarget = color.getOrCreateFramebuffer(backend.getBufferManager(), null);
        GL33C.glBindFramebuffer(GL33C.GL_DRAW_FRAMEBUFFER, drawTarget);
        GL33C.glViewport(0, 0, pixelWidth, pixelHeight);
        GL33C.glColorMask(true, true, true, true);
        GL33C.glActiveTexture(GL33C.GL_TEXTURE0);
        FontManager font = FontManager.getFontManager();
        if (!font.test()) throw new IllegalStateException("No dropdown font available");
        float scale = (float) mc.getWindow().getScaleFactor();
        font.render(pixelWidth, pixelHeight, 1.0F);
        font.update2();
        font.apply(scale);
        panelMenu.fitColumns(width, scale);
        float menuScale = panelMenu.scaleForWidth(width);
        font.render2(width / 2.0F, height / 2.0F, menuScale);
        panelMenu.render(font, logicalMouse(mouseX, width), logicalMouse(mouseY, height), width, height, menuScale);
        font.update3();
        font.update();
      } finally {
        state.update();
      }
    } catch (RuntimeException | LinkageError failure) {
      LoggerFactory.getLogger("Cinder").error("Opening classic controls after a dropdown failure", failure);
      FontManager.shutdown();
      mc.setScreen(classic.get());
      return;
    }
    if (panelMenu.isClosed()) mc.setScreen(parent);
  }

  private float logicalMouse(double value, int extent) {
    float menuScale = panelMenu.scaleForWidth(width);
    return (float) ((value - extent / 2.0) / menuScale + extent / 2.0);
  }

  @Override
  public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    if (client != null && client.world == null) renderPanoramaBackground(context, delta);
    context.applyBlur();
  }

  @Override
  public void render(DrawContext context, int mouseX, int mouseY, float delta) {
    renderMouseX = mouseX;
    renderMouseY = mouseY;
    int alpha = Math.round(255.0F * 0.22F * panelMenu.opacity());
    context.fill(0, 0, width, height, alpha << 24 | 460042);
  }

  public void renderOverlay() {
    if (client != null && client.currentScreen == this) {
      renderNanoVG(renderMouseX, renderMouseY);
    }
  }

  @Override public void close() {
    panelMenu.beginClose();
  }

  @Override public void removed() { DropdownRegistry.save(); }

  @Override
  public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubleClick) {
    if (click.button() >= 0 && click.button() <= 7 && panelMenu.mouseButton(click.button())) return true;
    if (panelMenu.capturesInput()) return panelMenu.click(
        logicalMouse(click.x(), width), logicalMouse(click.y(), height), click.button(), width, height);
    panelMenu.click(logicalMouse(click.x(), width), logicalMouse(click.y(), height),
        click.button(), width, height);
    return true;
  }

  @Override
  public boolean mouseDragged(net.minecraft.client.gui.Click click, double deltaX, double deltaY) {
    panelMenu.drag(logicalMouse(click.x(), width), logicalMouse(click.y(), height), width, height);
    return true;
  }

  @Override
  public boolean mouseReleased(net.minecraft.client.gui.Click click) {
    panelMenu.release();
    return true;
  }

  @Override
  public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
    panelMenu.scroll(logicalMouse(mouseX, width), logicalMouse(mouseY, height), verticalAmount, width, height);
    return true;
  }

  @Override
  public boolean keyPressed(KeyInput input) {
    int key = input.key();
    if (input.isPaste() && (panelMenu.editingText() || panelMenu.configsEditing()))
      return panelMenu.paste(client.keyboard.getClipboard());
    if (panelMenu.keyPressed(key)) return true;
    if (key == GLFW.GLFW_KEY_ESCAPE) {
      close();
      return true;
    }
    return super.keyPressed(input);
  }

  @Override
  public boolean charTyped(CharInput input) {
    return panelMenu.charTyped(input.codepoint()) || super.charTyped(input);
  }
}
