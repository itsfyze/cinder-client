package dev.cinder.fabric.effects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
public final class EspShaderRuntime {
    private static EspShaderMaskRenderer renderer;
    private static ClientWorld world;
    public static int queued, submitted, composited;
    private EspShaderRuntime() {}
    public static boolean active() {
        var client = MinecraftClient.getInstance();
        var esp = FabricVisualRuntime.espModule();
        return esp != null && esp.enabled() && esp.mode == dev.cinder.visuals.PlayerEspModule.Mode.SHADER && client.world != null && client.player != null;
    }
    public static void tick() {
        var client = MinecraftClient.getInstance();
        if (!active() || world != client.world) close();
    }
    public static EspShaderMaskRenderer begin() {
        if (!active()) { close(); return null; }
        var client = MinecraftClient.getInstance();
        if (world != client.world) close();
        world = client.world;
        if (renderer == null) renderer = new EspShaderMaskRenderer(client);
        renderer.begin(client.getWindow().getFramebufferWidth(), client.getWindow().getFramebufferHeight());
        return renderer;
    }
    public static EspShaderMaskRenderer get() { return renderer; }
    public static void noteQueued(int count) { queued += count; }
    public static void noteSubmitted() { submitted++; }
    public static void composite() {
        var esp = FabricVisualRuntime.espModule();
        if (active() && renderer != null && renderer.hasCommands()) {
            EspShaderComposite.draw(renderer.framebuffer(), MinecraftClient.getInstance().getFramebuffer(),
                Math.clamp(esp.outlineWidth, 1, 10), Math.clamp(esp.fillOpacity, 0f, 1f), esp.shapeMode.ordinal(), Math.max(esp.glowMultiplier, 0f));
            composited++;
        }
    }
    public static void close() {
        if (renderer != null) { renderer.close(); renderer = null; }
        world = null;
    }
}
