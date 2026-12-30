package dev.cinder.fabric.update;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;

/** Self-checks OS detection and safe selection of matching public release assets. */
public final class PlatformAssetCheck {
    private PlatformAssetCheck() {}

    public static void main(String[] args) {
        List<String> failures = new ArrayList<>();
        check(failures, "Windows detection", CinderUpdates.platformKey("Windows 11"), "windows");
        check(failures, "macOS detection", CinderUpdates.platformKey("Mac OS X"), "macos");
        check(failures, "Linux detection", CinderUpdates.platformKey("Linux"), "linux");
        check(failures, "unknown OS fallback", CinderUpdates.platformKey("FreeBSD"), "universal");

        JsonObject release = JsonParser.parseString("""
            {"assets":[
              {"name":"Cinder-Fabric-1.21.11-1.5.4-windows.jar","browser_download_url":"https://github.com/itsfyze/cinder-client/releases/download/v1.5.4/Cinder-Fabric-1.21.11-1.5.4-windows.jar"},
              {"name":"Cinder-Fabric-1.21.11-1.5.4-linux.jar","browser_download_url":"https://github.com/itsfyze/cinder-client/releases/download/v1.5.4/Cinder-Fabric-1.21.11-1.5.4-linux.jar"},
              {"name":"Cinder-Fabric-1.21.11-1.5.4-macos.jar","browser_download_url":"https://github.com/itsfyze/cinder-client/releases/download/v1.5.4/Cinder-Fabric-1.21.11-1.5.4-macos.jar"}
            ]}
            """).getAsJsonObject();
        checkAsset(failures, release, "Windows 11", "windows");
        checkAsset(failures, release, "Linux", "linux");
        checkAsset(failures, release, "Mac OS X", "macos");
        if (CinderUpdates.findPlatformAsset(release, "1.5.4", "FreeBSD") != null)
            failures.add("unknown OS unexpectedly selected a platform package");

        JsonObject unsafe = JsonParser.parseString("""
            {"assets":[{"name":"Cinder-Fabric-1.21.11-1.5.4-linux.jar","browser_download_url":"https://example.invalid/Cinder-Fabric-1.21.11-1.5.4-linux.jar"}]}
            """).getAsJsonObject();
        if (CinderUpdates.findPlatformAsset(unsafe, "1.5.4", "Linux") != null)
            failures.add("non-GitHub asset URL was accepted");

        int passed = 9 - failures.size();
        System.out.println("Platform asset check: " + passed + "/9 passed");
        if (!failures.isEmpty()) {
            failures.forEach(System.out::println);
            System.exit(1);
        }
    }

    private static void checkAsset(List<String> failures, JsonObject release, String osName, String suffix) {
        CinderUpdates.PlatformAsset asset = CinderUpdates.findPlatformAsset(release, "1.5.4", osName);
        String expected = "Cinder-Fabric-1.21.11-1.5.4-" + suffix + ".jar";
        if (asset == null || !asset.name().equals(expected) || !asset.url().contains("/" + expected))
            failures.add(osName + " did not select " + expected);
    }

    private static void check(List<String> failures, String name, String actual, String expected) {
        if (!expected.equals(actual)) failures.add(name + " expected " + expected + " but got " + actual);
    }
}
