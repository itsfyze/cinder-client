package dev.cinder.fabric.effects;

import com.mojang.authlib.GameProfile;
import dev.cinder.fabric.mixin.CosmeticChatAccess;
import dev.cinder.visuals.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.text.MutableText;
import net.minecraft.text.PlainTextContent;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.UUID;

public final class IdentityCosmeticRuntime {
    public enum Context { Nametag, TabList, Chat, Hud, Scoreboard }

    private static IdentityCosmeticRuntime runtime;
    private static GameProfile chatSender;
    private final SkinChangerModule selfSkin;
    private final OtherPlayerSkinChangerModule otherSkin;
    private final NameChangerModule selfName;
    private final OtherPlayerNameChangerModule otherName;
    private final CinderFriends friends;
    private final CosmeticSkins skins = new CosmeticSkins();
    private final Selection skinSelection = new Selection();
    private final Selection nameSelection = new Selection();
    private Map<String, Alias> chatAliases = Map.of();
    private final LinkedHashMap<UUID, GameProfile> recentSenders = new LinkedHashMap<>();
    private Object chatConnection;

    private IdentityCosmeticRuntime(VisualRegistry modules, CinderFriends friends) {
        selfSkin = (SkinChangerModule) modules.get("skin_changer");
        otherSkin = (OtherPlayerSkinChangerModule) modules.get("other_player_skin_changer");
        selfName = (NameChangerModule) modules.get("name_changer");
        otherName = (OtherPlayerNameChangerModule) modules.get("other_player_name_changer");
        this.friends = friends;
    }

    public static void install(VisualRegistry modules, CinderFriends friends) {
        runtime = new IdentityCosmeticRuntime(modules, friends);
    }

    public static Text skinStatus(String setting, String value) {
        if (runtime == null) return Text.empty();
        return switch (setting) {
            case "skinUsername", "replacementSkinUsername" -> runtime.skins.status(value);
            case "skinFile" -> runtime.skins.localStatus(value);
            default -> Text.empty();
        };
    }

    public static SkinTextures skin(GameProfile profile, SkinTextures original) {
        var state = runtime;
        if (state == null || (!state.selfSkin.enabled() && !state.otherSkin.enabled())) return original;
        var client = MinecraftClient.getInstance();
        if (client.player == null) return original;
        UUID self = client.player.getUuid();
        if (profile.id().equals(self) && state.selfSkin.enabled()) {
            var module = state.selfSkin;
            var skin = module.skinSource == SkinChangerModule.Source.LocalPng
                    ? state.skins.local(client, module.skinFile) : state.skins.username(client, module.skinUsername);
            if (skin != null) return skin.apply(original, module.model);
            // An explicit self source takes precedence even while loading or unavailable.
            if (module.skinSource == SkinChangerModule.Source.LocalPng || !module.skinUsername.isEmpty()) return original;
        }
        var module = state.otherSkin;
        if (module.enabled() && state.applies(module.applyTo, state.skinSelection, module.selectedPlayers,
                module.includeSelf, module.includeFriends, self, profile)) {
            var skin = state.skins.username(client, module.replacementSkinUsername);
            if (skin != null) return skin.apply(original, module.model);
        }
        return original;
    }

    public static String hudName(PlayerEntity player) {
        var state = runtime;
        var profile = player.getGameProfile();
        var alias = state == null ? null : state.alias(player.getUuid(), profile, Context.Hud);
        if (alias == null) return profile.name();
        return alias.hideOriginal ? alias.replacement : profile.name() + " (" + alias.replacement + ")";
    }

    public static Text name(PlayerEntity player, Text original, Context context) {
        return name(player.getGameProfile(), original, context);
    }

    public static Text name(GameProfile profile, Text original, Context context) {
        var state = runtime;
        if (state == null || original == null || (!state.selfName.enabled() && !state.otherName.enabled())) return original;
        var client = MinecraftClient.getInstance();
        var alias = client.player == null ? null : state.alias(client.player.getUuid(), profile, context);
        return alias == null ? original : alias.label(original);
    }

    public static Text identifiedName(String owner, Text original, Context context) {
        var state = runtime;
        if (state == null || original == null || (!state.selfName.enabled() && !state.otherName.enabled())) return original;
        var client = MinecraftClient.getInstance();
        if (client.player == null) return original;
        GameProfile self = client.player.getGameProfile();
        if (self.name().equalsIgnoreCase(owner)) return name(self, original, context);
        var connection = client.getNetworkHandler();
        var entry = connection == null ? null : connection.getPlayerListEntry(owner);
        return entry == null ? original : name(entry.getProfile(), original, context);
    }

    public static void withChatSender(GameProfile sender, Runnable addMessage) {
        GameProfile previous = chatSender;
        chatSender = sender;
        try {
            addMessage.run();
        } finally {
            chatSender = previous;
        }
    }

    public static GameProfile chatSender() { return chatSender; }

    public static void tick(MinecraftClient client) {
        var state = runtime;
        if (state == null) return;
        var connection = client.getNetworkHandler();
        if (state.chatConnection != connection) {
            state.chatConnection = connection;
            state.recentSenders.clear();
        }
        Map<String, Alias> next = Map.of();
        if (client.player != null && connection != null
                && ((state.selfName.enabled() && state.selfName.chat) || (state.otherName.enabled() && state.otherName.chat))) {
            var aliases = new HashMap<String, Alias>();
            var self = client.player.getGameProfile();
            for (var profile : state.recentSenders.values()) {
                addChatAlias(aliases, profile, state.alias(self.id(), profile, Context.Chat));
            }
            addChatAlias(aliases, self, state.alias(self.id(), self, Context.Chat));
            for (var entry : connection.getPlayerList()) {
                var profile = entry.getProfile();
                addChatAlias(aliases, profile, state.alias(self.id(), profile, Context.Chat));
            }
            next = aliases;
        }
        if (!next.equals(state.chatAliases)) {
            state.chatAliases = next;
            ((CosmeticChatAccess) client.inGameHud.getChatHud()).cinder$refreshVisibleMessages();
        }
    }

    private static void addChatAlias(Map<String, Alias> aliases, GameProfile profile, Alias alias) {
        if (alias != null) aliases.put(profile.name().toLowerCase(Locale.ROOT), alias);
    }

    public static Text chat(Text original, GameProfile sender) {
        var state = runtime;
        if (state == null || !(original.getContent() instanceof TranslatableTextContent content)) return original;
        var player = MinecraftClient.getInstance().player;
        if (player == null) return original;
        if (sender != null && state.recentSenders.putIfAbsent(sender.id(), sender) == null
                && state.recentSenders.size() > 100) {
            state.recentSenders.pollFirstEntry();
        }
        if (!state.selfName.enabled() && !state.otherName.enabled()) return original;
        Object[] args = content.getArgs();
        int index = switch (content.getKey()) {
            case "chat.type.text", "chat.type.announcement", "commands.message.display.incoming",
                 "commands.message.display.outgoing", "chat.type.emote" -> 0;
            case "chat.type.team.text", "chat.type.team.sent" -> 1;
            default -> -1;
        };
        Object[] rewritten = args.clone();
        if (index >= 0 && index < args.length) {
            Text label = label(args[index]);
            if (label == null) return original;
            if (sender != null) {
                Alias alias = state.alias(player.getUuid(), sender, Context.Chat);
                if (alias == null) return original;
                rewritten[index] = alias.label(label);
            } else {
                rewritten[index] = state.matchKnownLabel(label);
            }
        } else if (content.getKey().startsWith("death.attack.") || content.getKey().startsWith("death.fell.")) {
            for (int i = 0; i < Math.min(2, args.length); i++) {
                Text label = label(args[i]);
                if (label != null) rewritten[i] = state.matchKnownLabel(label);
            }
        } else return original;
        if (java.util.Arrays.equals(args, rewritten)) return original;
        MutableText result = Text.translatableWithFallback(content.getKey(), content.getFallback(), rewritten)
                .setStyle(original.getStyle());
        original.getSiblings().forEach(result::append);
        return result;
    }

    private Text matchKnownLabel(Text label) {
        Alias alias = chatAliases.get(label.getString().toLowerCase(Locale.ROOT));
        if (alias != null) return alias.label(label);
        Alias candidate = null;
        for (Alias known : chatAliases.values()) {
            if (!known.matches(label)) continue;
            if (candidate != null) return label;
            candidate = known;
        }
        return candidate == null ? label : candidate.label(label);
    }

    private static Text label(Object value) {
        return value instanceof Text text ? text : value instanceof String name ? Text.literal(name) : null;
    }

    private Alias alias(UUID self, GameProfile profile, Context context) {
        if (profile.id().equals(self) && selfName.enabled() && switch (context) {
            case Nametag -> selfName.nametags;
            case TabList -> selfName.tabList;
            case Chat -> selfName.chat;
            case Hud -> selfName.hud;
            case Scoreboard -> selfName.scoreboards;
        }) {
            return new Alias(profile.name(), selfName.customName, selfName.hideOriginalName);
        }
        if (otherName.enabled() && switch (context) {
            case Nametag -> otherName.nametags;
            case TabList -> otherName.tabList;
            case Chat -> otherName.chat;
            case Hud -> otherName.hud;
            case Scoreboard -> otherName.scoreboards;
        } && applies(otherName.applyTo, nameSelection, otherName.selectedPlayers, otherName.includeSelf,
                otherName.includeFriends, self, profile)) {
            return new Alias(profile.name(), otherName.customReplacementName, true);
        }
        return null;
    }

    private boolean applies(IdentityCosmetics.Scope scope, Selection selection, String selected, boolean includeSelf,
                            boolean includeFriends, UUID self, GameProfile profile) {
        return IdentityCosmetics.targets(scope, selection.get(selected), includeSelf, includeFriends, self,
                profile.id(), friends, profile.name());
    }

    private record Alias(String accountName, String replacement, boolean hideOriginal) {
        private static final Pattern NAME_TOKEN = Pattern.compile("[A-Za-z0-9_]+");

        boolean matches(Text original) {
            Matcher matcher = NAME_TOKEN.matcher(original.getString());
            while (matcher.find()) if (matcher.group().equalsIgnoreCase(accountName)) return true;
            return false;
        }

        Text label(Text original) {
            if (!hideOriginal) return original.copy().append(Text.literal(" (" + replacement + ")"));
            Text rewritten = replaceName(original);
            return rewritten != original ? rewritten : Text.literal(replacement).setStyle(original.getStyle());
        }

        private Text replaceName(Text original) {
            MutableText result = null;
            if (original.getContent() instanceof PlainTextContent literal) {
                Matcher matcher = NAME_TOKEN.matcher(literal.string());
                StringBuilder changed = new StringBuilder();
                while (matcher.find()) {
                    if (matcher.group().equalsIgnoreCase(accountName)) {
                        matcher.appendReplacement(changed, Matcher.quoteReplacement(replacement));
                    }
                }
                if (!changed.isEmpty()) result = Text.literal(matcher.appendTail(changed).toString());
            }
            var siblings = original.getSiblings();
            for (int index = 0; index < siblings.size(); index++) {
                Text sibling = siblings.get(index);
                Text next = replaceName(sibling);
                if (next != sibling && result == null) {
                    result = original.copyContentOnly();
                    siblings.subList(0, index).forEach(result::append);
                }
                if (result != null) result.append(next);
            }
            return result == null ? original : result.setStyle(original.getStyle());
        }
    }

    private static final class Selection {
        private String text = "";
        private Set<UUID> players = Set.of();

        Set<UUID> get(String source) {
            if (!source.equals(text)) {
                text = source;
                players = IdentityCosmetics.parsePlayers(source);
            }
            return players;
        }
    }
}
