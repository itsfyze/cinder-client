package dev.cinder.fabric.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.cinder.fabric.ui.CinderNotifications;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Native GitHub Releases update checker. All network work is asynchronous and never
 * blocks startup, gameplay or rendering. Requests go only to the Cinder release API
 * and browsers only open the release page. Nothing is downloaded, installed or executed.
 */
public final class CinderUpdates {
    /** The only remote endpoint the checker contacts. */
    private static final String RELEASES_URL = "https://api.github.com/repos/itsfyze/cinder-client/releases/latest";
    private static final String RELEASES_PAGE = "https://github.com/itsfyze/cinder-client/releases";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final long CHECK_INTERVAL_MILLIS = 3_600_000L; // one hour
    private static final int CACHE_FILE_LIMIT = 16384;

    private static final Logger LOGGER = LoggerFactory.getLogger("Cinder");
    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .connectTimeout(TIMEOUT).followRedirects(HttpClient.Redirect.NEVER).build();

    private enum Status { IDLE, CHECKING, UP_TO_DATE, UPDATE_AVAILABLE, OFFLINE }

    private static final String BUNDLED_CHANGELOG =
        "Cinder 1.5.3\n\n"
        + "- Dropdown: every module and setting now has a description tooltip; favorites star/panel; ranked search with clearer no-match states.\n"
        + "- Updates: in-client Updates overlay with GitHub release check, cached changelog, and release-page link (no auto-download/install).\n"
        + "- Configs: native Config Manager modal for create, rename, duplicate, apply, save, delete, import/export, and reset; active profile is clearer and profile handling is safer.\n"
        + "- Modules: bound key shown on rows/tooltip, per-module reset to defaults, and a confirm-armed Disable all with a one-click restore-point action.\n"
        + "- Polish: HUD editor and theme screen aligned to the dropdown style; center guides/snap controls in the HUD editor; compact-layout fixes for small GUI scales.\n"
        + "- Fixes: OneConfig open-key reset is healed automatically; Xray exposed-only vanilla path fixed; config search/filter and profile-delete edge cases fixed.\n"
        + "- Quality: long-session and clean-environment QA hardening; Cinder is now licensed GPL-3.0-or-later.";

    private static String currentVersion = "";
    private static String latestVersion = "";
    private static String releasePage = RELEASES_PAGE;
    private static String selectedDownloadUrl = "";
    private static String selectedAssetName = "";
    private static String selectedPlatform = "";
    private static String changelog = "";
    private static String lastNotified = "";
    private static String seenVersion = "";
    private static Status status = Status.IDLE;
    private static long lastCheckMillis;
    private static boolean automatic = true;
    private static boolean startupQueued;

    /** Version plus release-notes body from one API response. */
    private record ReleaseInfo(String version, String body) {}
    record PlatformAsset(String name, String url) {}

    private CinderUpdates() {}

    /** Reads the cache, captures the installed version and schedules the startup check. */
    public static synchronized void start() {
        if (startupQueued) return;
        startupQueued = true;
        currentVersion = FabricLoader.getInstance().getModContainer("cinder")
            .map(container -> container.getMetadata().getVersion().getFriendlyString()).orElse("");
        loadCache();
        LOGGER.info("Cinder update checker ready; installed version {}", currentVersion);
        if (!automatic) return;
        if (lastCheckMillis > 0 && System.currentTimeMillis() - lastCheckMillis < CHECK_INTERVAL_MILLIS
            && !latestVersion.isBlank()) {
            status = isNewer(latestVersion, currentVersion) ? Status.UPDATE_AVAILABLE : Status.UP_TO_DATE;
            notifyIfNew();
            return;
        }
        CompletableFuture.delayedExecutor(10, TimeUnit.SECONDS).execute(CinderUpdates::checkQuietly);
    }

    /** Manual check from the interface; refreshes the cache and reports the result. */
    public static synchronized void checkNow() {
        status = Status.CHECKING;
        fetch().whenComplete((info, failure) -> {
            synchronized (CinderUpdates.class) {
                if (failure != null) {
                    status = Status.OFFLINE;
                    LOGGER.info("Cinder update check failed: {}", String.valueOf(failure.getMessage()));
                    return;
                }
                status = isNewer(info.version(), currentVersion) ? Status.UPDATE_AVAILABLE : Status.UP_TO_DATE;
                notifyIfNew();
            }
        });
    }

    /** Quiet startup path; failures change state without notifying the player. */
    private static void checkQuietly() {
        synchronized (CinderUpdates.class) {
            if (status == Status.CHECKING) return;
            status = Status.CHECKING;
        }
        fetch().whenComplete((info, failure) -> {
            synchronized (CinderUpdates.class) {
                if (failure != null) {
                    status = Status.OFFLINE;
                    LOGGER.info("Cinder startup update check failed: {}", String.valueOf(failure.getMessage()));
                    return;
                }
                status = isNewer(info.version(), currentVersion) ? Status.UPDATE_AVAILABLE : Status.UP_TO_DATE;
                notifyIfNew();
            }
        });
    }

    private static CompletableFuture<ReleaseInfo> fetch() {
        HttpRequest request = HttpRequest.newBuilder(URI.create(RELEASES_URL))
            .timeout(TIMEOUT)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Cinder-Client-Update-Checker")
            .GET().build();
        return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
            .thenApply(response -> {
                if (response.statusCode() != 200)
                    throw new IllegalStateException("GitHub responded " + response.statusCode());
                JsonElement root = JsonParser.parseString(response.body());
                JsonObject payload = root.isJsonObject() ? root.getAsJsonObject() : new JsonObject();
                if (isFlag(payload, "prerelease") || isFlag(payload, "draft"))
                    throw new IllegalStateException("Latest GitHub release is a prerelease or draft");
                String tag = optionalText(payload, "tag_name");
                String name = optionalText(payload, "name");
                if (tag.isBlank() && name.isBlank()) throw new IllegalStateException("Release payload missing a version");
                if (!optionalText(payload, "html_url").isBlank()) releasePage = optionalText(payload, "html_url");
                String version = (tag.isBlank() ? name : tag);
                String body = changelogText(optionalText(payload, "body"));
                String normalizedVersion = version.startsWith("v") || version.startsWith("V")
                    ? version.substring(1) : version;
                PlatformAsset asset = findPlatformAsset(payload, normalizedVersion, System.getProperty("os.name", ""));
                synchronized (CinderUpdates.class) {
                    latestVersion = normalizedVersion;
                    changelog = body;
                    selectedPlatform = platformKey(System.getProperty("os.name", ""));
                    selectedAssetName = asset == null ? "" : asset.name();
                    selectedDownloadUrl = asset == null ? "" : asset.url();
                    lastCheckMillis = System.currentTimeMillis();
                    saveCache();
                }
                return new ReleaseInfo(latestVersion, body);
            });
    }

    /** Plain-text changelog from the release body: bounded, links collapsed to their labels. */
    static String changelogText(String body) {
        if (body == null || body.isBlank()) return "";
        String text = body;
        StringBuilder cleaned = new StringBuilder();
        for (String line : text.split("\n")) {
            if (line.contains("<!--")) break; // release-notes tail comments and automation markers stop the parse
            cleaned.append(line).append('\n');
        }
        text = cleaned.toString()
            .replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1")
            .replace("\\r\\n", "\n")
            .strip();
        if (text.length() > 8000) text = text.substring(0, 8000) + "…";
        return text;
    }

    private static boolean isFlag(JsonObject payload, String key) {
        JsonElement element = payload.get(key);
        return element != null && element.isJsonPrimitive() && element.getAsBoolean();
    }

    private static String optionalText(JsonObject payload, String key) {
        JsonElement element = payload.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : "";
    }

    public static String platformKey(String osName) {
        String os = osName == null ? "" : osName.toLowerCase(Locale.ROOT);
        if (os.contains("win")) return "windows";
        if (os.contains("mac") || os.contains("darwin")) return "macos";
        if (os.contains("linux")) return "linux";
        return "universal";
    }

    static PlatformAsset findPlatformAsset(JsonObject release, String version, String osName) {
        String platform = platformKey(osName);
        if (platform.equals("universal")) return null;
        JsonElement assetsElement = release.get("assets");
        if (assetsElement == null || !assetsElement.isJsonArray()) return null;
        String expectedName = "Cinder-Fabric-1.21.11-" + version + "-" + platform + ".jar";
        for (JsonElement item : assetsElement.getAsJsonArray()) {
            if (!item.isJsonObject()) continue;
            JsonObject asset = item.getAsJsonObject();
            if (!optionalText(asset, "name").equals(expectedName)) continue;
            String url = optionalText(asset, "browser_download_url");
            try {
                URI uri = URI.create(url);
                if (!"https".equalsIgnoreCase(uri.getScheme()) || !"github.com".equalsIgnoreCase(uri.getHost())
                    || !uri.getPath().startsWith("/itsfyze/cinder-client/releases/download/")) return null;
            } catch (IllegalArgumentException invalid) {
                return null;
            }
            return new PlatformAsset(expectedName, url);
        }
        return null;
    }

    /**
     * Numeric semantic comparison of dotted versions. A trailing suffix such as
     * -patch-1 makes the version newer than the same plain numbers.
     */
    public static synchronized boolean isNewer(String candidate, String installed) {
        String candidateCore = candidate == null ? "" : candidate.strip();
        String installedCore = installed == null ? "" : installed.strip();
        if (candidateCore.startsWith("v") || candidateCore.startsWith("V")) candidateCore = candidateCore.substring(1);
        if (installedCore.startsWith("v") || installedCore.startsWith("V")) installedCore = installedCore.substring(1);
        String candidateSuffix = "";
        String installedSuffix = "";
        int candidateCut = candidateCore.indexOf('-');
        int installedCut = installedCore.indexOf('-');
        if (candidateCut >= 0) { candidateSuffix = candidateCore.substring(candidateCut + 1); candidateCore = candidateCore.substring(0, candidateCut); }
        if (installedCut >= 0) { installedSuffix = installedCore.substring(installedCut + 1); installedCore = installedCore.substring(0, installedCut); }
        int[] candidateParts = numeric(candidateCore);
        int[] installedParts = numeric(installedCore);
        for (int i = 0; i < Math.max(candidateParts.length, installedParts.length); i++) {
            int left = i < candidateParts.length ? candidateParts[i] : 0;
            int right = i < installedParts.length ? installedParts[i] : 0;
            if (left != right) return left > right;
        }
        if (candidateSuffix.isBlank() || candidateSuffix.equals(installedSuffix)) return false;
        if (installedSuffix.isBlank()) return true;
        return compareSuffixes(candidateSuffix, installedSuffix) > 0;
    }

    /**
     * Natural suffix comparison: digit runs compare numerically ("patch-10" > "patch-2"),
     * other runs compare lexically; a suffix that only extends an equal prefix is newer.
     */
    private static int compareSuffixes(String candidate, String installed) {
        int ci = 0, ii = 0;
        while (ci < candidate.length() && ii < installed.length()) {
            char a = candidate.charAt(ci), b = installed.charAt(ii);
            if (Character.isDigit(a) && Character.isDigit(b)) {
                int ai = ci, bi = ii;
                while (ai < candidate.length() && Character.isDigit(candidate.charAt(ai))) ai++;
                while (bi < installed.length() && Character.isDigit(installed.charAt(bi))) bi++;
                int anStart = ci, bnStart = ii;
                while (anStart < ai - 1 && candidate.charAt(anStart) == '0') anStart++;
                while (bnStart < bi - 1 && installed.charAt(bnStart) == '0') bnStart++;
                int alen = ai - anStart, blen = bi - bnStart;
                if (alen != blen) return alen > blen ? 1 : -1;
                int cmp = candidate.substring(anStart, ai).compareTo(installed.substring(bnStart, bi));
                if (cmp != 0) return cmp;
                ci = ai;
                ii = bi;
            } else if (a != b) {
                return a > b ? 1 : -1;
            } else {
                ci++;
                ii++;
            }
        }
        if (ci < candidate.length()) return 1;
        if (ii < installed.length()) return -1;
        return 0;
    }

    private static int[] numeric(String core) {
        if (core.isBlank()) return new int[0];
        String[] pieces = core.split("\\.");
        int[] values = new int[pieces.length];
        for (int i = 0; i < pieces.length; i++) {
            try { values[i] = Integer.parseInt(pieces[i].strip()); }
            catch (NumberFormatException failure) { values[i] = 0; }
        }
        return values;
    }

    /** One notification per release tag; repeats are suppressed through the cache. */
    private static void notifyIfNew() {
        if (status != Status.UPDATE_AVAILABLE) return;
        if (latestVersion.equals(lastNotified)) return;
        lastNotified = latestVersion;
        saveCache();
        LOGGER.info("Cinder update available: {} installed, {} published", currentVersion, latestVersion);
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> CinderNotifications.push("Cinder Updates",
            "Version " + latestVersion + " is available. Open the menu and choose Updates.",
            CinderNotifications.Type.INFO));
    }

    public static synchronized String currentVersion() { return currentVersion; }
    public static synchronized String latestVersion() { return latestVersion; }
    public static synchronized String releasePage() { return releasePage; }
    public static synchronized String platformLabel() {
        return switch (platformKey(System.getProperty("os.name", ""))) {
            case "windows" -> "Windows";
            case "macos" -> "macOS";
            case "linux" -> "Linux";
            default -> "this platform";
        };
    }
    public static synchronized String downloadActionLabel() {
        return selectedDownloadUrl.isBlank() ? "Open release page" : platformLabel() + " JAR";
    }
    /** Cached release-notes text for the latest release; empty until a check succeeds. */
    public static synchronized String changelog() { return changelog; }

    /** Bundled notes for the installed version, shown when no remote changelog is cached. */
    public static synchronized String bundledChangelog() { return BUNDLED_CHANGELOG; }

    /** Notes to display in the Updates overlay: remote release notes when cached, else bundled. */
    public static synchronized String displayChangelog() {
        return changelog == null || changelog.isBlank() ? BUNDLED_CHANGELOG : changelog;
    }

    /** True on the first launch after installing a new Cinder version. */
    public static synchronized boolean needsWhatsNew() {
        return currentVersion != null && !currentVersion.isBlank() && !currentVersion.equals(seenVersion);
    }

    /** Mark the current version's notes as seen (persisted). */
    public static synchronized void markWhatsNewSeen() {
        if (currentVersion == null || currentVersion.isBlank() || currentVersion.equals(seenVersion)) return;
        seenVersion = currentVersion;
        saveCache();
    }
    public static synchronized String statusText() {
        return switch (status) {
            case IDLE -> "Not checked yet";
            case CHECKING -> "Checking…";
            case UP_TO_DATE -> "You are up to date";
            case UPDATE_AVAILABLE -> "Update available: " + latestVersion;
            case OFFLINE -> "Could not reach GitHub; try again later";
        };
    }
    public static synchronized boolean updateAvailable() { return status == Status.UPDATE_AVAILABLE; }
    public static synchronized boolean automatic() { return automatic; }

    public static synchronized void setAutomatic(boolean enabled) {
        automatic = enabled;
        saveCache();
    }

    /** Open the matching platform JAR when published, otherwise open the release page. */
    public static synchronized void openReleasePage() {
        MinecraftClient client = MinecraftClient.getInstance();
        String page = selectedDownloadUrl.isBlank() ? releasePage : selectedDownloadUrl;
        client.execute(() -> {
            try {
                Util.getOperatingSystem().open(URI.create(page));
            } catch (Exception failure) {
                LOGGER.warn("Could not open the Cinder release page", failure);
            }
        });
    }

    private static Path cachePath() {
        return FabricLoader.getInstance().getConfigDir().resolve("cinder-updates.json");
    }

    private static void loadCache() {
        try {
            Path file = cachePath();
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return;
            byte[] bytes = Files.readAllBytes(file);
            if (bytes.length > CACHE_FILE_LIMIT) return;
            JsonElement root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
            JsonObject payload = root.isJsonObject() ? root.getAsJsonObject() : new JsonObject();
            latestVersion = optionalText(payload, "latestVersion");
            lastNotified = optionalText(payload, "lastNotified");
            seenVersion = optionalText(payload, "seenVersion");
            changelog = optionalText(payload, "changelog");
            String cachedPlatform = optionalText(payload, "downloadPlatform");
            String cachedUrl = optionalText(payload, "selectedDownloadUrl");
            String cachedAsset = optionalText(payload, "selectedAssetName");
            if (cachedPlatform.equals(platformKey(System.getProperty("os.name", "")))
                && findPlatformAssetUrlIsSafe(cachedAsset, cachedUrl)) {
                selectedPlatform = cachedPlatform;
                selectedAssetName = cachedAsset;
                selectedDownloadUrl = cachedUrl;
            }
            lastCheckMillis = payload.has("lastCheckMillis") && payload.get("lastCheckMillis").isJsonPrimitive()
                ? payload.get("lastCheckMillis").getAsLong() : 0L;
            if (payload.has("automatic") && payload.get("automatic").isJsonPrimitive())
                automatic = payload.get("automatic").getAsBoolean();
        } catch (Exception failure) {
            LOGGER.info("Could not read the Cinder update cache; starting fresh");
        }
    }

    private static void saveCache() {
        try {
            Path file = cachePath();
            JsonObject payload = new JsonObject();
            payload.addProperty("latestVersion", latestVersion);
            payload.addProperty("lastNotified", lastNotified);
            payload.addProperty("seenVersion", seenVersion);
            payload.addProperty("changelog", changelog);
            payload.addProperty("downloadPlatform", platformKey(System.getProperty("os.name", "")));
            payload.addProperty("selectedAssetName", selectedAssetName);
            payload.addProperty("selectedDownloadUrl", selectedDownloadUrl);
            payload.addProperty("lastCheckMillis", lastCheckMillis);
            payload.addProperty("automatic", automatic);
            Path temp = Files.createTempFile(file.getParent(), ".cinder-updates-", ".tmp");
            try {
                Files.writeString(temp, payload.toString(), StandardCharsets.UTF_8);
                dev.cinder.fabric.PortableFileMoves.moveReplacing(temp, file);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (Exception failure) {
            LOGGER.info("Could not save the Cinder update cache");
        }
    }

    private static boolean findPlatformAssetUrlIsSafe(String assetName, String url) {
        if (assetName.isBlank() || url.isBlank()) return false;
        try {
            URI uri = URI.create(url);
            return "https".equalsIgnoreCase(uri.getScheme()) && "github.com".equalsIgnoreCase(uri.getHost())
                && uri.getPath().startsWith("/itsfyze/cinder-client/releases/download/")
                && assetName.startsWith("Cinder-Fabric-1.21.11-") && assetName.endsWith(".jar");
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }
}
