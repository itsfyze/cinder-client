package dev.cinder.fabric;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

public final class CinderProfileCheck {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("cinder-profile-check-");
        String recoveryFixture = System.getProperty("cinder.recoveryFixture");
        if (recoveryFixture != null) recoveryCheck(root.resolve("actual-recovery"), Files.readString(Path.of(recoveryFixture)));
        Path live = root.resolve("cinder-fabric.json");
        Path folder = root.resolve("cinder-profiles");
        Path marker = folder.resolve("active.txt");
        CinderCore core = new CinderCore();
        CinderProfiles profiles = new CinderProfiles(core, live, Map.of());
        profiles.start();
        check(profiles.saveCurrent() == null);
        check(Files.isRegularFile(live));
        check(profiles.getActiveId() == null);
        WatermarkLayout liveHud = new WatermarkLayout(core.getLayout());
        var original = profiles.create("Original");
        core.getModules().get("jump_circles").setEnabled(true);
        check(core.getModules().get("jump_circles").update("maxRadius", new JsonPrimitive(2.5)));
        check(core.getModules().get("ambience").update("skyQuality", new JsonPrimitive("Low")));
        check(core.getModules().get("ambience").update("skyMode", new JsonPrimitive("NORMAL")));
        check(core.getModules().get("weather").update("customColor", new JsonPrimitive(0xFFAABBDD)));
        var armor = core.getModules().get("armor_status");
        for (var field : Map.of("x", 71, "y", 26, "scale", 1.5).entrySet())
            check(armor.update(field.getKey(), new JsonPrimitive(field.getValue())));
        armor.setEnabled(true);
        check(core.getModules().get("fast_place").update("experienceBottles", new JsonPrimitive(true)));
        check(core.getModules().get("right_clicker").update("experienceBottles", new JsonPrimitive(true)));
        var playerEsp = core.getModules().get("player_esp");
        check(playerEsp.update("friendColorEnabled", new JsonPrimitive(false)));
        check(playerEsp.update("friendColor", new JsonPrimitive(0xA3B4C5)));
        check(!playerEsp.update("friendColor", new JsonPrimitive(-1)));
        check(core.getFriends().add("ExampleFriend"));
        core.getFriends().toggle(java.util.UUID.fromString("12345678-1234-1234-1234-123456789abc"), "AnotherFriend");
        core.getFriends().middleClick = false;
        core.getLayout().addProperty("style", "beta");
        core.getLayout().addProperty("themeColor", 0x3B82F6);
        for (String theme : new String[]{"old", "beta"}) {
            core.getLayout().add(theme, json("""
                {"animations":false,"background":false,"animationSpeed":1.5,
                 "panels":{"Cinder":{"x":92,"y":53,"width":128,"height":180,"collapsed":true,"visible":true},
                           "Blatant":{"x":124,"y":80,"width":124,"height":100,"collapsed":true,"visible":false}}}
                """));
        }
        liveHud.setScale(1.5);
        liveHud.setVisible(false);
        liveHud.move(80, 90, 400, 250, liveHud.place(400, 250, 60, 12));
        core.getLayout().addProperty("unrelatedOption", "private-fixture");
        JsonObject expected = profiles.capture();
        profiles.save(original.getId());
        Path originalFile = folder.resolve(original.getId() + ".json");
        var timestamp = Files.getLastModifiedTime(originalFile);
        profiles.autoSave();
        check(timestamp.equals(Files.getLastModifiedTime(originalFile)));

        var alternate = profiles.create("Alternate");
        profiles.reset();
        check(profiles.getActiveId().equals(alternate.getId()));
        check(liveHud.getScale() == 1 && liveHud.getVisible());
        check(profiles.capture().getAsJsonObject("layout").get("themeColor").getAsInt() == dev.cinder.fabric.ui.CinderTheme.DEFAULT_RGB);
        check(core.getModules().get("freelook").getEnabled());
        check(core.getFriends().size() == 0);
        profiles.load(original.getId());
        check(profiles.capture().equals(expected));
        var beforeTrident = expected.deepCopy();
        for (String id : new String[]{"trident_boost", "speed", "high_jump", "step", "fast_break", "no_fall", "fast_use", "spider", "jesus", "boat_no_clip", "vehicle_fly", "elytra_fly"}) beforeTrident.getAsJsonObject("modules").remove(id);
        var migrated = profiles.previewCode(CinderConfigCode.INSTANCE.encode("Before AC Off", beforeTrident));
        var migratedProfile = profiles.applyImport(migrated);
        check(profiles.capture().equals(expected));
        profiles.load(original.getId());
        profiles.delete(migratedProfile.getId());
        check(liveHud.getScale() == 1.5 && !liveHud.getVisible());

        String code = profiles.export(original.getId());
        check(code.matches("[A-Z0-9]+"));
        check(CinderConfigCode.INSTANCE.decode(code).getSecond().equals(json(expected.toString())));
        check(!code.contains("private-fixture"));

        Path jsonImport = root.resolve("Current JSON.json");
        Files.writeString(jsonImport, expected.toString());
        var rawJsonProfile = profiles.importFile(jsonImport);
        check(profiles.capture().equals(expected));
        check(rawJsonProfile.getName().equals("Current JSON"));
        check(profiles.importFile(jsonImport).getName().equals("Current JSON (2)"));
        var namedImport = profiles.importFile(originalFile);
        check(namedImport.getName().equals("Original (2)") && profiles.capture().equals(expected));
        var invalidTheme = expected.deepCopy();
        invalidTheme.getAsJsonObject("layout").addProperty("themeColor", 16_777_216);
        Files.writeString(jsonImport, invalidTheme.toString());
        rejects(() -> profiles.importFile(jsonImport));
        Files.writeString(jsonImport, "{ incomplete");
        rejects(() -> profiles.importFile(jsonImport));
        check(profiles.getActiveId().equals(namedImport.getId()) && profiles.capture().equals(expected));
        profiles.load(original.getId());
        for (var profile : profiles.list()) {
            if (profile.getName().startsWith("Current JSON") || profile.getName().equals("Original (2)")) {
                profiles.delete(profile.getId());
            }
        }
        System.out.println("Unnamed save, JSON import, duplicate names, theme profiles and rejection without state changes passed");

        // Beta.2 profiles / CND141 share codes do not have these new fields.
        // Import should supply OFF defaults without discarding any older settings.
        JsonObject beta2Snapshot = expected.deepCopy();
        beta2Snapshot.getAsJsonObject("modules").getAsJsonObject("fast_place")
            .getAsJsonObject("settings").remove("experienceBottles");
        beta2Snapshot.getAsJsonObject("modules").getAsJsonObject("right_clicker")
            .getAsJsonObject("settings").remove("experienceBottles");
        var oldProfile = profiles.importAndLoad(CinderConfigCode.INSTANCE.encode("Beta2 Original", beta2Snapshot));
        check(core.getModules().get("fast_place").value("experienceBottles").equals(false));
        check(core.getModules().get("right_clicker").value("experienceBottles").equals(false));
        profiles.delete(oldProfile.getId());
        profiles.load(original.getId());
        check(profiles.capture().equals(expected));

        // STap schema upgrade: old millisecond values must NOT become tick values.
        JsonObject oldTapSnapshot = expected.deepCopy();
        var oldTapFields = oldTapSnapshot.getAsJsonObject("modules")
                .getAsJsonObject("stap").getAsJsonObject("settings");
        for (String modern : new String[]{"minHoldTicks", "maxHoldTicks", "cooldownMin", "cooldownMax",
                "requireTargetInFront", "targetConeDeg", "minSpeed", "minSprintTicks", "tapType"}) {
            oldTapFields.remove(modern);
        }
        oldTapFields.addProperty("minHold", 50);
        oldTapFields.addProperty("maxHold", 100);
        oldTapFields.addProperty("cooldown", 300);
        oldTapFields.addProperty("requireForward", false);
        var migratedTapProfile = profiles.importAndLoad(
                CinderConfigCode.INSTANCE.encode("Legacy STap settings", oldTapSnapshot));
        var migratedTap = core.getModules().get("stap");
        check(migratedTap.value("minHoldTicks").equals(2));
        check(migratedTap.value("maxHoldTicks").equals(4));
        check(!migratedTap.getKeys().contains("tapType"));
        check(migratedTap.value("cooldownMin").equals(400));
        check(migratedTap.value("cooldownMax").equals(900));
        var migratedTapFields = profiles.capture().getAsJsonObject("modules")
                .getAsJsonObject("stap").getAsJsonObject("settings");
        check(!migratedTapFields.has("minHold") && !migratedTapFields.has("cooldown")
                && !migratedTapFields.has("requireForward"));
        profiles.delete(migratedTapProfile.getId());
        profiles.load(original.getId());
        check(profiles.capture().equals(expected));

        var legacyForward = expected.deepCopy();
        var legacyModules = legacyForward.getAsJsonObject("modules");
        legacyModules.remove("wtap");
        var oldSpacing = legacyModules.getAsJsonObject("stap");
        oldSpacing.addProperty("enabled", true);
        oldSpacing.getAsJsonObject("settings").addProperty("tapType", "W_TAP");
        oldSpacing.getAsJsonObject("settings").addProperty("chance", 72);
        var oldBindings = legacyForward.getAsJsonObject("cinderKeybinds");
        oldBindings.remove("wtap");
        oldBindings.addProperty("stap", "key.keyboard.f9");
        var wTapProfile = profiles.importAndLoad(CinderConfigCode.INSTANCE.encode("Legacy WTap", legacyForward));
        var wTapSettings = core.getModules().get("wtap");
        check(wTapSettings.getEnabled() && !migratedTap.getEnabled());
        check(wTapSettings.value("chance").equals(72) && migratedTap.value("chance").equals(72));
        check(wTapSettings.update("chance", new JsonPrimitive(90)));
        profiles.save(wTapProfile.getId());
        profiles.load(original.getId());
        profiles.load(wTapProfile.getId());
        check(wTapSettings.value("chance").equals(90) && migratedTap.value("chance").equals(72));
        profiles.delete(wTapProfile.getId());
        profiles.load(original.getId());
        check(profiles.capture().equals(expected));

        var legacyXray = expected.deepCopy();
        var oreFields = legacyXray.getAsJsonObject("modules").getAsJsonObject("xray").getAsJsonObject("settings");
        oreFields.entrySet().removeIf(entry -> entry.getKey().endsWith("Color"));
        for (String key : new String[]{"ironOre", "deepslateIronOre", "redstoneOre", "deepslateRedstoneOre"}) {
            oreFields.remove(key);
        }
        oreFields.addProperty("diamondOre", false);
        oreFields.addProperty("opacity", 50);
        var oreProfile = profiles.importAndLoad(CinderConfigCode.INSTANCE.encode("Legacy ores", legacyXray));
        var ores = core.getModules().get("xray");
        check(ores.value("diamondOre").equals(false) && ores.value("opacity").equals(50));
        check(ores.value("ironOre").equals(true) && ores.value("deepslateIronOre").equals(true));
        check(ores.value("redstoneOre").equals(true) && ores.value("deepslateRedstoneOre").equals(true));
        check(ores.value("diamondOreColor").equals(-1) && ores.value("ironOreColor").equals(-1));
        var restoredOres = profiles.capture();
        oreFields.addProperty("ironOreColor", 0x1000000);
        rejects(() -> profiles.importAndLoad(CinderConfigCode.INSTANCE.encode("Invalid RGB", legacyXray)));
        check(profiles.capture().equals(restoredOres));
        profiles.delete(oreProfile.getId());
        profiles.load(original.getId());
        check(profiles.capture().equals(expected));
        System.out.println("Prior Xray selections migrated and invalid RGB rejected without modifying the active setup");

        var legacyEsp = expected.deepCopy();
        var espFields = legacyEsp.getAsJsonObject("modules").getAsJsonObject("player_esp").getAsJsonObject("settings");
        espFields.remove("friendColor");
        espFields.remove("friendColorEnabled");
        espFields.addProperty("color", 0xFF123ABC);
        var priorEsp = profiles.importAndLoad(CinderConfigCode.INSTANCE.encode("Before Friend Color", legacyEsp));
        check(playerEsp.value("friendColorEnabled").equals(true));
        check(playerEsp.value("friendColor").equals(0x00FF00));
        check(playerEsp.value("color").equals(0xFF123ABC));
        var beforeBadEsp = profiles.capture();
        for (int invalid : new int[]{-1, 0x1000000}) {
            espFields.addProperty("friendColor", invalid);
            rejects(() -> profiles.importAndLoad(CinderConfigCode.INSTANCE.encode("Invalid Friend Color", legacyEsp)));
            check(profiles.capture().equals(beforeBadEsp));
        }
        profiles.delete(priorEsp.getId());
        profiles.load(original.getId());
        check(profiles.capture().equals(expected));
        System.out.println("Legacy Player ESP profiles retained normal color, gained Friend Color defaults, and rejected invalid RGB");

        var imported = profiles.importAndLoad("  " + code.toLowerCase(java.util.Locale.ROOT) + "\n");
        check(imported.getName().equals("Original (2)"));
        check(profiles.capture().equals(expected));
        var copy = profiles.duplicate(imported.getId());
        check(copy.getName().equals("Original (2) copy"));
        check(profiles.getActiveId().equals(imported.getId()));
        check(profiles.rename(copy.getId(), "Renamed").getName().equals("Renamed"));
        rejects(() -> profiles.rename(copy.getId(), "original"));
        profiles.delete(copy.getId());
        check(profiles.list().stream().noneMatch(item -> item.getId().equals(copy.getId())));

        JsonObject broken = expected.deepCopy();
        broken.getAsJsonObject("modules").remove("activity_chunks"); // predates that module
        broken.getAsJsonObject("modules").getAsJsonObject("ambience").getAsJsonObject("settings")
                .addProperty("skyQuality", "unsupported");
        var damagedProfile = new JsonObject();
        damagedProfile.addProperty("name", "Invalid setting");
        damagedProfile.addProperty("updated", 0);
        damagedProfile.add("snapshot", broken.deepCopy());
        recoveryCheck(root.resolve("invalid-setting"), damagedProfile.toString());
        rejects(() -> profiles.importAndLoad(CinderConfigCode.INSTANCE.encode("Broken", broken)));
        var damage = broken.getAsJsonObject("modules").getAsJsonObject("ambience").getAsJsonObject("settings");
        damage.remove("skyQuality");
        rejects(() -> profiles.importAndLoad(CinderConfigCode.INSTANCE.encode("Missing setting", broken)));
        damage.addProperty("skyQuality", "Low");
        damage.addProperty("skyIntensity", Float.MAX_VALUE);
        rejects(() -> profiles.importAndLoad(CinderConfigCode.INSTANCE.encode("Invalid range", broken)));
        var invertedTap = expected.deepCopy();
        invertedTap.getAsJsonObject("modules").getAsJsonObject("stap").getAsJsonObject("settings")
                .addProperty("minDelay", 400);
        rejects(() -> profiles.importAndLoad(CinderConfigCode.INSTANCE.encode("Inverted STap delay", invertedTap)));
        rejects(() -> profiles.importAndLoad(code.substring(0, code.length() - 1)));
        rejects(() -> profiles.importAndLoad(code.substring(0, 55) + "!" + code.substring(56)));
        rejects(() -> profiles.importAndLoad("CND141" + "A".repeat(150_000)));
        rejects(() -> profiles.importAndLoad(" ".repeat(300_001)));
        rejects(() -> profiles.importAndLoad(rawCode("x".repeat(512_001))));
        rejects(() -> profiles.importAndLoad(rawCode("{\"format\":2,\"name\":\"Old\",\"data\":{}}")));
        rejects(() -> profiles.importAndLoad(rawCode("{\"data\":" + "[".repeat(100) + "0" + "]".repeat(100) + "}")));
        check(profiles.capture().equals(expected));
        check(profiles.list().size() == 3);

        Files.delete(marker);
        Files.createDirectory(marker);
        rejects(() -> profiles.load(alternate.getId()));
        check(profiles.getActiveId().equals(imported.getId()));
        check(profiles.capture().equals(expected));
        check(json(Files.readString(live)).equals(json(expected.toString())));
        rejects(() -> profiles.importAndLoad(code));
        check(profiles.list().size() == 3);
        Files.delete(marker);
        Files.writeString(marker, imported.getId());

        core.getFriends().add("SavedAtQuit");
        profiles.autoSave();
        JsonObject savedAtQuit = profiles.capture();
        Files.writeString(folder.resolve(".cinder-interrupted.tmp"), "unfinished");
        CinderCore restarted = new CinderCore();
        CinderProfiles restartedProfiles = new CinderProfiles(restarted, live, Map.of());
        restartedProfiles.start();
        check(restartedProfiles.getActiveId().equals(imported.getId()));
        check(restartedProfiles.capture().equals(savedAtQuit));

        Path importedFile = folder.resolve(imported.getId() + ".json");
        Files.writeString(importedFile, "damaged");
        CinderProfiles recovered = new CinderProfiles(restarted, live, Map.of());
        recovered.start();
        check(recovered.getActiveId().equals(imported.getId()));
        check(recovered.capture().equals(expected));
        check(recovered.getWarning().startsWith("Recovered"));
        Files.writeString(folder.resolve("f2ee2804-a09f-45ba-b6c6-2b5cf6bf955f.json"), "corruption");
        check(recovered.list().size() == 3);
        var importedBackup = CinderConfigFiles.INSTANCE.backup(importedFile);
        var tombstone = importedFile.resolveSibling(importedFile.getFileName() + ".deleted");
        var backupBeforeDelete = Files.readString(importedBackup);
        Files.createDirectory(tombstone);
        Files.writeString(tombstone.resolve("locked-fixture"), "keep");
        rejects(() -> recovered.delete(imported.getId()));
        check(recovered.getActiveId().equals(imported.getId()));
        if (!Files.isRegularFile(importedBackup) || !Files.readString(importedBackup).equals(backupBeforeDelete))
            throw new AssertionError("Failed deletion discarded the recovery backup");
        Files.delete(tombstone.resolve("locked-fixture"));
        Files.delete(tombstone);
        recovered.delete(imported.getId());
        check(recovered.getActiveId() == null);
        var detached = new CinderProfiles(restarted, live, Map.of());
        detached.start();
        check(detached.getActiveId() == null && detached.capture().equals(expected));
        check(detached.list().size() == 2);
        Files.writeString(importedBackup, backupBeforeDelete);
        Files.writeString(tombstone, "interrupted deletion after moving the primary file");
        var afterInterruptedDelete = new CinderProfiles(restarted, live, Map.of());
        afterInterruptedDelete.start();
        check(afterInterruptedDelete.list().size() == 2 && !Files.exists(importedFile));

        // Regression: deleting the ACTIVE profile with unsaved live changes keeps the store usable.
        // Deleting used to tombstone the profile first, so the marker update's autosave read failed
        // and left the active marker stale (every later profile operation threw until restart).
        Path dirtyLive = root.resolve("dirty-delete").resolve("cinder-fabric.json");
        Files.createDirectories(dirtyLive.getParent());
        CinderCore dirtyCore = new CinderCore();
        CinderProfiles dirtyStore = new CinderProfiles(dirtyCore, dirtyLive, Map.of());
        dirtyStore.start();
        var dirtyProfile = dirtyStore.create("Dirty Active");
        dirtyCore.getModules().get("jump_circles").setEnabled(true);
        dirtyStore.delete(dirtyProfile.getId());
        check(dirtyStore.getActiveId() == null);
        check(dirtyStore.create("After Dirty Delete") != null);
        var afterDirty = new CinderProfiles(new CinderCore(), dirtyLive, Map.of());
        afterDirty.start();
        check(afterDirty.list().size() == 1 && "After Dirty Delete".equals(afterDirty.list().get(0).getName()));

        Path legacyLive = root.resolve("legacy").resolve("cinder-fabric.json");
        Files.createDirectories(legacyLive.getParent());
        JsonObject legacy = expected.deepCopy();
        legacy.remove("cinderKeybinds");
        legacy.remove("profileSchema");
        legacy.getAsJsonObject("modules").remove("activity_chunks");
        Files.writeString(legacyLive, legacy.toString());
        CinderProfiles migration = new CinderProfiles(restarted, legacyLive, Map.of());
        migration.start();
        check(migration.capture().equals(expected));
        Files.writeString(CinderConfigFiles.INSTANCE.backup(legacyLive), legacy.toString());
        Files.writeString(legacyLive, "{ incomplete");
        migration = new CinderProfiles(restarted, legacyLive, Map.of());
        migration.start();
        check(migration.capture().equals(expected));
        check(migration.getWarning().startsWith("Recovered"));
        Path partialPath = root.resolve("partial-legacy").resolve("cinder-fabric.json");
        Files.createDirectories(partialPath.getParent());
        Files.writeString(partialPath, """
            {"schema":1,"modules":{"no_slow":{"settings":{"slowPercent":80}},
             "jump_circles":{"enabled":true,"settings":{"maxRadius":2.5}}}}
            """);
        var partial = new CinderProfiles(restarted, partialPath, Map.of());
        partial.start();
        check(partial.getWarning() != null && partial.getWarning().contains("older config"));
        check(restarted.getModules().get("no_slow").value("slowPercent").equals(0));
        check(restarted.getModules().get("jump_circles").getEnabled());
        check(restarted.getModules().get("jump_circles").value("maxRadius").equals(2.5f));
        migrationAndActivity(root.resolve("upgrade"));
        fullProfileRoundTrip(root.resolve("all-settings"));
        var library = new CinderProfiles(new CinderCore(), root.resolve("preview/cinder.json"), Map.of());
        var previewSource = library.create("Before preview");
        var preview = library.previewCode(library.export(previewSource.getId()));
        check(preview.getRecognized() == 118 && preview.getUnsupported().isEmpty());
        check(library.list().size() == 1 && library.getActiveId().equals(previewSource.getId()));
        var confirmed = library.applyImport(preview);
        check(confirmed.getName().equals("Before preview (2)") && library.getActiveId().equals(confirmed.getId()));
        if (args.length > 0) historicalCodes(root.resolve("share"), Path.of(args[0]));
        System.out.println("Cinder profile CRUD, all persistence categories except runtime keybindings, autosave, restart, backups, rollback, privacy and malicious share-code limits passed");
    }

    private static void migrationAndActivity(Path root) throws Exception {
        Files.createDirectories(root);
        var core = new CinderCore();
        var profiles = new CinderProfiles(core, root.resolve("first.json"), Map.of());
        profiles.start();
        var activity = core.getModules().get("activity_chunks");
        var sus = core.getModules().get("sus_chunks");
        activity.setEnabled(true);
        sus.setEnabled(false);
        check(activity.update("countKelp", new JsonPrimitive(false)));
        check(sus.update("serverData", new JsonPrimitive(false)));
        var original = profiles.create("Independent");
        var expected = profiles.capture();
        var states = expected.getAsJsonObject("modules");
        var saved = states.getAsJsonObject("activity_chunks");
        check(saved.get("enabled").getAsBoolean());
        check(!saved.getAsJsonObject("settings").get("countKelp").getAsBoolean());
        check(saved.getAsJsonObject("settings").size() == activity.getKeys().size());
        check(!states.getAsJsonObject("sus_chunks").get("enabled").getAsBoolean());
        var preview = profiles.previewCode(profiles.export(original.getId()));
        profiles.applyImport(preview);
        check(profiles.capture().equals(expected));

        var legacy = expected.deepCopy();
        var old = legacy.getAsJsonObject("modules");
        old.add("sus_chunks", old.remove("activity_chunks"));
        var migrated = CinderProfileSnapshotKt.profileSnapshot(core, legacy, false, null);
        check(migrated.getAsJsonObject("modules").get("activity_chunks").equals(saved));
        check(!migrated.getAsJsonObject("modules").has("sus_chunks"));
        var empty = expected.deepCopy();
        empty.getAsJsonObject("modules").getAsJsonObject("activity_chunks").add("settings", new JsonObject());
        CinderProfileSnapshotKt.profileSnapshot(core, empty, false, null);

        for (String variant : java.util.List.of("both", "cave_sus", "cave_analyzer")) {
            var older = expected.deepCopy();
            for (String id : java.util.List.of("cave_analyzer", "cave_sus"))
                if (variant.equals("both") || variant.equals(id)) older.getAsJsonObject("modules").remove(id);
            for (boolean named : new boolean[] {false, true}) {
                var dir = root.resolve(variant + (named ? "-profile" : "-local"));
                Files.createDirectories(dir);
                var live = dir.resolve("cinder-fabric.json");
                var envelope = new JsonObject();
                var file = live;
                if (named) {
                    Path folder = Files.createDirectories(dir.resolve("cinder-profiles"));
                    envelope.addProperty("name", "Migration fixture");
                    envelope.addProperty("updated", 19);
                    envelope.addProperty("customMetadata", "retained");
                    envelope.add("snapshot", older);
                    file = folder.resolve(original.getId() + ".json");
                    Files.writeString(folder.resolve("active.txt"), original.getId());
                }
                var input = (named ? envelope : older).toString();
                Files.writeString(file, input);
                var upgraded = new CinderProfiles(new CinderCore(), live, Map.of());
                upgraded.start();
                check(upgraded.capture().equals(expected));
                check(json(Files.readString(live)).equals(json(expected.toString())));
                check(Files.readString(CinderConfigFiles.INSTANCE.backup(file)).equals(input));
                var output = json(Files.readString(file));
                if (named) {
                    check(output.get("customMetadata").getAsString().equals("retained"));
                    check(output.get("snapshot").equals(json(expected.toString())));
                }
                var time = Files.getLastModifiedTime(file);
                var repeated = new CinderProfiles(new CinderCore(), live, Map.of());
                repeated.start();
                check(repeated.capture().equals(expected) && Files.getLastModifiedTime(file).equals(time));
                try (var files = Files.list(dir.resolve("cinder-profiles"))) {
                    check(files.noneMatch(item -> item.getFileName().toString().startsWith("before-mirror-repair-")));
                }
            }
        }
        System.out.println("Activity and SusChunks independence, legacy split, 116/117 module local and active profile upgrades passed");
    }

    private static void fullProfileRoundTrip(Path root) throws Exception {
        var core = new CinderCore();
        var live = root.resolve("cinder-fabric.json");
        var profiles = new CinderProfiles(core, live, Map.of());
        int changedFields = 0;
        for (var module : core.getModules().values()) {
            try {
                module.setEnabled(true);
            } catch (NullPointerException headless) {
                // Modules that need a live MinecraftClient cannot be enabled in this harness.
            }
            for (String key : module.getKeys()) {
                Object before = module.value(key);
                JsonPrimitive value;
                if (before instanceof Boolean flag) value = new JsonPrimitive(!flag);
                else if (before instanceof Number number) {
                    var range = module.range(key);
                    double start = ((Number) range.getStart()).doubleValue();
                    double end = ((Number) range.getEndInclusive()).doubleValue();
                    double next = number.doubleValue() == start ? end : start;
                    if (key.toLowerCase(java.util.Locale.ROOT).endsWith("color"))
                        value = new JsonPrimitive(module.isRgbSetting(key) ? 0x123456 : 0xFF123456);
                    else if (number instanceof Integer) value = new JsonPrimitive(Math.round(next));
                    else value = new JsonPrimitive(next);
                } else {
                    String selected = before instanceof Enum<?> e ? e.name() : before.toString();
                    var editor = module.textField(key);
                    String next = editor != null ? switch (editor) {
                        case SEED -> "-123456789";
                        case BLOCK_COLORS -> "minecraft:stone=#123456,minecraft:obsidian=#654321";
                        case BLOCK_IDS -> "minecraft:stone,minecraft:obsidian";
                        case USERNAME -> "Notch";
                        case PNG -> "test-skin.png";
                        case ALIAS -> "local_alias";
                        case PLAYERS -> "45555555-4444-4444-8444-444444444444";
                    } : key.equals("entities") ? "minecraft:player,minecraft:zombie"
                        : module.options(key).stream().filter(option -> !option.equals(selected)).findFirst().orElse(selected);
                    value = new JsonPrimitive(next);
                }
                if (!module.update(key, value)) throw new AssertionError("Could not configure " + module.getId() + "." + key);
                if (!before.equals(module.value(key))) changedFields++;
            }
        }
        var all = profiles.create("All configured");
        var expected = profiles.capture();
        var blankCore = new CinderCore();
        var restarted = new CinderProfiles(blankCore, live, Map.of());
        restarted.start();
        check(restarted.capture().equals(expected));
        blankCore.getFriends().add("SecondProfileFriend");
        var alternate = restarted.create("Alternate");
        var other = restarted.capture();
        for (int i = 0; i < 5; i++) {
            restarted.load(all.getId());
            check(restarted.capture().equals(expected));
            restarted.load(alternate.getId());
            check(restarted.capture().equals(other));
        }
        check(changedFields > 100);
        System.out.printf("Named profiles round-tripped all %d modules and %d changed settings through restart and repeated switches%n",
            core.getModules().size(), changedFields);
    }

    private static void recoveryCheck(Path root, String original) throws Exception {
        Path live = root.resolve("cinder-fabric.json");
        Path folder = root.resolve("cinder-profiles");
        Files.createDirectories(folder);
        String id = "12345678-1234-1234-1234-123456789abc";
        Path profile = folder.resolve(id + ".json");
        Files.writeString(profile, original);
        Files.writeString(folder.resolve("active.txt"), id);
        var core = new CinderCore();
        var profiles = new CinderProfiles(core, live, Map.of());
        var originalSnapshot = json(original).getAsJsonObject("snapshot");
        var normalized = CinderProfileSnapshotKt.profileSnapshot(core, originalSnapshot, false, cause -> kotlin.Unit.INSTANCE);
        rejects(() -> CinderProfileSnapshotKt.profileSnapshot(core, originalSnapshot, false, null));
        check(profiles.list().size() == 1);
        profiles.start();
        check(id.equals(profiles.getActiveId()) && profiles.getWarning().contains("missing or invalid"));
        profiles.load(id);
        var recovered = profiles.capture();
        check(normalized.getAsJsonObject("layout").equals(recovered.getAsJsonObject("layout")));
        for (var module : normalized.getAsJsonObject("modules").entrySet()) {
            var actual = recovered.getAsJsonObject("modules").getAsJsonObject(module.getKey());
            var saved = module.getValue().getAsJsonObject();
            check(actual.get("enabled").equals(saved.get("enabled")));
            for (var setting : saved.getAsJsonObject("settings").entrySet()) {
                var value = actual.getAsJsonObject("settings").get(setting.getKey());
                if (!json("{\"value\":" + value + "}").get("value").equals(setting.getValue()))
                    throw new AssertionError("Recovery changed " + module.getKey() + "." + setting.getKey());
            }
        }
        profiles.saveCurrent();
        check(Files.readString(CinderConfigFiles.INSTANCE.backup(profile)).equals(original));
        var restarted = new CinderProfiles(new CinderCore(), live, Map.of());
        restarted.start();
        check(id.equals(restarted.getActiveId()) && restarted.getWarning() == null && recovered.equals(restarted.capture()));
        System.out.println("Saved profile recovered, original backed up, and restart matched");
    }

    private static void historicalCodes(Path root, Path fixtures) throws Exception {
        var core = new CinderCore();
        var profiles = new CinderProfiles(core, root.resolve("cinder-fabric.json"), Map.of());
        var newModuleDefaults = profiles.capture().getAsJsonObject("modules");
        for (int release : new int[]{1, 2, 3, 4}) {
            var base = fixtures.resolve("beta" + release);
            if (release > 2 && !Files.exists(base.resolveSibling(base.getFileName() + ".code"))) continue;
            var expected = json(Files.readString(base.resolveSibling(base.getFileName() + ".json")));
            var imported = profiles.importAndLoad(Files.readString(base.resolveSibling(base.getFileName() + ".code")));
            var modules = expected.getAsJsonObject("modules");
            if (release < 3) {
                for (String id : new String[]{"fast_place", "right_clicker"})
                    modules.getAsJsonObject(id).getAsJsonObject("settings").addProperty("experienceBottles", false);
            }
            for (String id : new String[]{"item_esp", "enchantment_shader", "fire"})
                modules.getAsJsonObject(id).getAsJsonObject("settings").addProperty("customColor", -1);
            modules.getAsJsonObject("fire").getAsJsonObject("settings").addProperty("opacity", .9);
            modules.getAsJsonObject("ambience").getAsJsonObject("settings").addProperty("waterColor", -1);
            var espFields = modules.getAsJsonObject("player_esp").getAsJsonObject("settings");
            espFields.addProperty("friendColorEnabled", true);
            espFields.addProperty("friendColor", 0x00FF00);
            var expectedOutline = modules.getAsJsonObject("block_effects").getAsJsonObject("settings");
            newModuleDefaults.getAsJsonObject("block_effects").getAsJsonObject("settings").entrySet()
                .forEach(field -> { if (!expectedOutline.has(field.getKey())) expectedOutline.add(field.getKey(), field.getValue()); });
            var migrated = profiles.capture().getAsJsonObject("modules");
            for (String id : new String[]{"stap", "wtap", "xray", "freecam", "skin_changer", "other_player_skin_changer", "name_changer", "other_player_name_changer", "fly", "reach", "mace_hud", "trajectory_preview"}) {
                if (!modules.has(id)) check(newModuleDefaults.get(id).equals(migrated.remove(id)));
            }

            if (!json(migrated.toString()).equals(json(modules.toString()))) {
                for (var entry : modules.entrySet()) {
                    var value = migrated.get(entry.getKey());
                    if (value == null || !json(entry.getValue().toString()).equals(json(value.toString()))) {
                        throw new AssertionError("Beta." + release + " " + entry.getKey() + ": " + entry.getValue() + " != " + value);
                    }
                }
                throw new AssertionError("Extra saved module state in Beta." + release);
            }
            check(profiles.capture().get("friends").equals(expected.get("friends")));
            expected.getAsJsonObject("layout").addProperty("themeColor", dev.cinder.fabric.ui.CinderTheme.DEFAULT_RGB);
            check(json(profiles.capture().get("layout").toString()).equals(expected.get("layout")));
            profiles.delete(imported.getId());
            System.out.println("Imported fully populated code from original Beta." + release + " codec");
        }
    }

    private static JsonObject json(String value) {
        return JsonParser.parseString(value).getAsJsonObject();
    }

    private static void check(boolean result) {
        if (!result) throw new AssertionError("Config profile check failed");
    }

    private static void rejects(Checked action) throws Exception {
        try {
            action.run();
        } catch (Exception expected) {
            return;
        }
        throw new AssertionError("Expected the config operation to fail");
    }

    private static String rawCode(String json) throws Exception {
        var stream = new ByteArrayOutputStream();
        try (var zipped = new GZIPOutputStream(stream)) {
            zipped.write(json.getBytes(StandardCharsets.UTF_8));
        }
        byte[] bytes = stream.toByteArray();
        stream.write(Arrays.copyOf(MessageDigest.getInstance("SHA-256").digest(bytes), 8));
        StringBuilder code = new StringBuilder("CND141");
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        int bits = 0;
        int buffer = 0;
        for (byte value : stream.toByteArray()) {
            buffer = (buffer << 8) | (value & 255);
            bits += 8;
            while (bits >= 5) {
                bits -= 5;
                code.append(alphabet.charAt((buffer >>> bits) & 31));
            }
        }
        if (bits != 0) code.append(alphabet.charAt((buffer << (5 - bits)) & 31));
        return code.toString();
    }

    @FunctionalInterface
    private interface Checked {
        void run() throws Exception;
    }
}
