package dev.cinder.basefinding.parity.compat;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.util.Identifier;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
public final class ParityHost {
    public static final org.slf4j.Logger LOG = dev.cinder.fabric.CinderLog.logger();
    private ParityHost() {}
    private static dev.cinder.visuals.VisualRegistry registry;
    private static dev.cinder.visuals.CinderFriends friends;
    public static void attach(dev.cinder.visuals.VisualRegistry value) { registry = value; }
    public static void setFriends(dev.cinder.visuals.CinderFriends value) { friends = value; }
    public static boolean isFriend(net.minecraft.entity.player.PlayerEntity player) {
        return friends != null && friends.contains(player.getUuid(), player.getGameProfile().name());
    }
    public static boolean enabled(String id) { return registry != null && registry.get(id) != null && registry.get(id).enabled(); }
    public static dev.cinder.visuals.PlayerEspModule playerEsp() { return registry == null ? null : (dev.cinder.visuals.PlayerEspModule) registry.get("player_esp"); }
    public static boolean activityPlayerTrailsEnabled() {
        return registry != null && registry.get("activity_inspector") instanceof dev.cinder.visuals.ExplorationEvidence.ActivityInspector activity
            && activity.enabled() && activity.players && activity.trails;
    }
    private static dev.cinder.visuals.FpsOptimizer optimizer() {
        return registry == null ? null : (dev.cinder.visuals.FpsOptimizer) registry.get("fps_optimizer");
    }
    public static boolean optimizing() { var f=optimizer(); return f != null && f.optimizing(); }
    public static boolean frustumCulling() { var f=optimizer(); return f == null || f.frustumCulling; }
    public static long scanBudgetNanos() { var f=optimizer(); return f == null ? 2000000L : (long)(f.scanBudgetMs * 1000000f); }
    public static java.util.Collection<dev.cinder.basefinding.parity.module.Module> activeModules() {
        return LegacyBridge.activeModules();
    }
    public static void registerTexture(Identifier id, NativeImage image) {
        LinearTexture texture;
        try { texture = new LinearTexture(id::toString, image); }
        catch (RuntimeException | Error failure) {
            try { image.close(); } catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
        try { MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture); }
        catch (RuntimeException failure) {
            try { texture.close(); } catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }
    private static final class LinearTexture extends NativeImageBackedTexture {
        LinearTexture(Supplier<String> name, NativeImage image) { super(name, image); }
        @Override public GpuSampler getSampler() {
            return RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
        }
    }
}