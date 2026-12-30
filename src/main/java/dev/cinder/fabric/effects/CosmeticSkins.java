package dev.cinder.fabric.effects;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import dev.cinder.visuals.IdentityCosmetics;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

final class CosmeticSkins {
    private static final Logger LOGGER = LoggerFactory.getLogger("Cinder");
    private static final Identifier LOCAL = Identifier.of("cinder", "cosmetic/local_skin");
    private static final AssetInfo.TextureAsset LOCAL_ASSET = new AssetInfo.TextureAssetInfo(LOCAL, LOCAL);
    private static final byte[] PNG_SIGNATURE = HexFormat.of().parseHex("89504e470d0a1a0a");
    private final Cache<String, Lookup> profiles =
            CacheBuilder.newBuilder().maximumSize(32).expireAfterAccess(10, TimeUnit.MINUTES).build();
    private String localName = "";
    private Replacement local;
    private boolean localFailed;
    private long localRequest;

    private record Lookup(long startedAt, CompletableFuture<Optional<Replacement>> result) {}

    record Replacement(AssetInfo.TextureAsset body, PlayerSkinType model) {
        SkinTextures apply(SkinTextures original, IdentityCosmetics.Model override) {
            PlayerSkinType type = switch (override) {
                case Auto -> model;
                case Classic -> PlayerSkinType.WIDE;
                case Slim -> PlayerSkinType.SLIM;
            };
            return new SkinTextures(body, original.cape(), original.elytra(), type, false);
        }
    }

    Replacement username(MinecraftClient client, String name) {
        if (name.isEmpty() || !IdentityCosmetics.Field.USERNAME.accepts(name)) return null;
        String key = name.toLowerCase(Locale.ROOT);
        long now = System.nanoTime();
        var previous = profiles.getIfPresent(key);
        if (previous != null && previous.result.isDone() && previous.result.getNow(Optional.empty()).isEmpty()
                && now - previous.startedAt >= TimeUnit.MINUTES.toNanos(1)) {
            profiles.asMap().remove(key, previous);
        }
        var lookup = profiles.asMap().computeIfAbsent(key, query -> new Lookup(now, CompletableFuture.supplyAsync(
                () -> client.getApiServices().profileResolver().getProfileByName(query), Util.getIoWorkerExecutor()
        ).thenCompose(profile -> profile.map(found -> client.getSkinProvider().fetchSkinTextures(found)
                .thenApply(skin -> skin.filter(textures -> !textures.body().equals(DefaultSkinHelper.getSkinTextures(found).body()))
                        .map(textures -> new Replacement(textures.body(), textures.model()))))
                .orElseGet(() -> CompletableFuture.completedFuture(Optional.empty()))
        ).exceptionally(error -> {
            LOGGER.warn("Could not look up the public Minecraft skin for {}", query, error);
            return Optional.empty();
        })));
        return lookup.result.getNow(Optional.empty()).orElse(null);
    }

    Text status(String username) {
        if (username.isEmpty()) return Text.literal("Original skin");
        var lookup = profiles.getIfPresent(username.toLowerCase(Locale.ROOT));
        if (lookup == null) return Text.literal("Skin loads when the module is enabled");
        if (!lookup.result.isDone()) return Text.literal("Looking up public Minecraft skin…");
        return Text.literal(lookup.result.getNow(Optional.empty()).isPresent()
                ? "Skin ready" : "Skin unavailable. Check the username or try again later.");
    }

    Text localStatus(String filename) {
        if (filename.isEmpty()) return Text.literal("Original skin");
        if (!filename.equals(localName)) return Text.literal("PNG loads when the module is enabled");
        if (localFailed) return Text.literal("Could not load this PNG. Check the file and dimensions.");
        return Text.literal(local == null ? "Loading PNG…" : "Skin ready");
    }

    Replacement local(MinecraftClient client, String filename) {
        if (filename.isEmpty() || !IdentityCosmetics.Field.PNG.accepts(filename)) return null;
        if (filename.equals(localName)) return local;
        long request = ++localRequest;
        localName = filename;
        localFailed = false;
        local = null;
        client.getTextureManager().destroyTexture(LOCAL);
        CompletableFuture.supplyAsync(() -> {
            try {
                return readPng(filename);
            } catch (IOException | RuntimeException error) {
                LOGGER.warn("Could not load a local Cinder skin PNG: {}", error.getMessage());
                return null;
            }
        }, Util.getIoWorkerExecutor()).thenAccept(image -> client.execute(() -> {
            if (request != localRequest) {
                if (image != null) image.close();
                return;
            }
            if (image == null) {
                localFailed = true;
                return;
            }
            try {
                var texture = new NativeImageBackedTexture(() -> "Cinder local skin", image);
                var optimizer = FabricVisualRuntime.fpsOptimizer();
                if (optimizer != null && optimizer.optimizing()) texture.setImage(null);
                client.getTextureManager().registerTexture(LOCAL, texture);
                local = new Replacement(LOCAL_ASSET, PlayerSkinType.WIDE);
            } catch (RuntimeException error) {
                image.close();
                localFailed = true;
                LOGGER.warn("Could not register the local Cinder skin", error);
            }
        }));
        return null;
    }

    private static NativeImage readPng(String filename) throws IOException {
        var directory = FabricLoader.getInstance().getConfigDir().resolve("cinder-skins");
        Files.createDirectories(directory);
        if (Files.isSymbolicLink(directory) || !directory.toRealPath().equals(directory.getParent().toRealPath().resolve("cinder-skins"))) {
            throw new IOException("The skin folder must be inside the Cinder config directory");
        }
        try (var channel = Files.newByteChannel(directory.resolve(filename), StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
             var stream = Channels.newInputStream(channel)) {
            byte[] png = stream.readNBytes(131073);
            if (png.length < 24 || png.length > 131072) throw new IOException("Invalid PNG size");
            ByteBuffer header = ByteBuffer.wrap(png);
            if (header.getLong() != ByteBuffer.wrap(PNG_SIGNATURE).getLong() || header.getInt() != 13
                    || header.getInt() != 0x49484452 || header.getInt() != 64 || header.getInt() != 64) {
                throw new IOException("The PNG must be 64 × 64 pixels");
            }
            return NativeImage.read(png);
        }
    }
}
