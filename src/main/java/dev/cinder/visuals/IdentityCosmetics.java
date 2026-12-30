package dev.cinder.visuals;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

public final class IdentityCosmetics {
    public enum Scope { AllPlayers, SelectedPlayers }
    public enum Model { Auto, Classic, Slim }

    public enum Field {
        BLOCK_IDS(128000, "Select blocks from the registry; unavailable IDs are retained"),
        BLOCK_COLORS(128000, "Select blocks and edit their individual RGB colors"),
        SEED(20, "Signed numeric world seed"),
        USERNAME(16, "Minecraft username, or blank to keep the original skin"),
        PNG(80, "PNG filename in config/cinder-skins (64 x 64)"),
        ALIAS(32, "1-32 characters: any letters, numbers, symbols or spaces. No control characters or section signs."),
        PLAYERS(1216, "Comma-separated player UUIDs, up to 32");

        public final int maxLength;
        public final String hint;

        Field(int maxLength, String hint) {
            this.maxLength = maxLength;
            this.hint = hint;
        }

        public boolean accepts(String text) {
            if (text.length() > maxLength || !text.equals(text.strip())) return false;
            return switch (this) {
                case BLOCK_IDS -> text.isEmpty() || java.util.Arrays.stream(text.split(",", -1)).allMatch(id -> id.strip().matches("(?:[a-z0-9_.-]+:)?[a-z0-9_/.-]+"));
                case BLOCK_COLORS -> text.isEmpty() || java.util.Arrays.stream(text.split(",", -1)).allMatch(
                        entry -> entry.strip().matches("(?:[a-z0-9_.-]+:)?[a-z0-9_/.-]+=#[A-Fa-f0-9]{6}"));
                case SEED -> text.isEmpty() || validSeed(text);
                case USERNAME -> text.isEmpty() || USER.matcher(text).matches();
                case PNG -> text.isEmpty() || PNG_NAME.matcher(text).matches();
                case ALIAS -> ALIAS_TEXT.matcher(text).matches();
                case PLAYERS -> text.isEmpty() || parsePlayers(text).size() == text.split(",", -1).length;
            };
        }
    }

    private static final Pattern USER = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern PNG_NAME = Pattern.compile("[A-Za-z0-9_-][A-Za-z0-9_. -]{0,75}\\.png", Pattern.CASE_INSENSITIVE);
    private static final Pattern ALIAS_TEXT = Pattern.compile("[^\\p{Cc}\\p{Cs}\\x{A7}]{1,32}");
    private static final Pattern UUID_TEXT = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}", Pattern.CASE_INSENSITIVE);

    private IdentityCosmetics() {}

    private static boolean validSeed(String text) {
        try {
            Long.parseLong(text);
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    public static Field field(VisualModule module, String key) {
        if ((module instanceof PassiveChunkDetector.BlockNotifier || module instanceof PassiveChunkDetector.BlockEsp) && key.equals("blocks")) return Field.BLOCK_IDS;
        if (module instanceof PassiveChunkDetector.BlockEsp && (key.equals("blockColors") || key.equals("tracerColors"))) return Field.BLOCK_COLORS;
        if ((module instanceof SeedChunkFinder || module instanceof ExplorationEvidence.ChunkScanner) && key.equals("seed")) return Field.SEED;
        if (module instanceof dev.cinder.basefinding.cave.CaveAnalyzerModule && key.equals("worldSeed")) return Field.SEED;
        if (module instanceof SkinChangerModule) return switch (key) {
            case "skinUsername" -> Field.USERNAME;
            case "skinFile" -> Field.PNG;
            default -> null;
        };
        if (module instanceof OtherPlayerSkinChangerModule) return switch (key) {
            case "replacementSkinUsername" -> Field.USERNAME;
            case "selectedPlayers" -> Field.PLAYERS;
            default -> null;
        };
        if (module instanceof NameChangerModule && key.equals("customName")) return Field.ALIAS;
        if (module instanceof OtherPlayerNameChangerModule) return switch (key) {
            case "customReplacementName" -> Field.ALIAS;
            case "selectedPlayers" -> Field.PLAYERS;
            default -> null;
        };
        return null;
    }

    public static Set<UUID> parsePlayers(String text) {
        if (text.isEmpty() || text.length() > Field.PLAYERS.maxLength) return Set.of();
        var ids = new HashSet<UUID>();
        for (String part : text.split(",", -1)) {
            String id = part.strip();
            if (ids.size() == 32 || !UUID_TEXT.matcher(id).matches() || !ids.add(UUID.fromString(id))) return Set.of();
        }
        return Set.copyOf(ids);
    }

    public static boolean targets(Scope scope, Set<UUID> selected, boolean includeSelf, boolean includeFriends,
                                  UUID self, UUID player, CinderFriends friends, String name) {
        if (player.equals(self) && !includeSelf) return false;
        if (!includeFriends && friends.contains(player, name)) return false;
        return scope == Scope.AllPlayers || selected.contains(player);
    }
}
