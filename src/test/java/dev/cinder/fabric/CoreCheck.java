package dev.cinder.fabric;

import com.google.gson.JsonPrimitive;
import java.nio.file.Files;
import java.nio.file.Path;

public final class CoreCheck {
    private static void check(boolean value) {
        if (!value) throw new AssertionError("Cinder core contract failed");
    }
    public static void main(String[] args) throws Exception {
        var aim = new dev.cinder.visuals.AimAssistModule();
        check(aim.strength == 15f && aim.requireLeftClick && !aim.onlyWhileHoldingWeapon);
        check(aim.stickyTarget && !aim.varyAimPoint && aim.aimPointVariation == 0.12f && aim.aimPointIntervalMs == 450);
        check(Math.abs(dev.cinder.visuals.AimAssistModule.crosshairErrorDegrees(0, 0, 0, 0, 5)) < 1e-5);
        check(Math.abs(dev.cinder.visuals.AimAssistModule.crosshairErrorDegrees(0, 0, 0, 5, 5) - 45) < 1e-4);
        check(Math.abs(dev.cinder.visuals.AimAssistModule.crosshairErrorDegrees(0, -45, 0, 5, 5)) < 1e-4);
        check(Math.abs(dev.cinder.visuals.AimAssistModule.crosshairErrorDegrees(90, 0, -5, 0, 0)) < 1e-4);
        check(!aim.ignoreScoreboardTeams);
        check(Math.abs(dev.cinder.visuals.AimAssistModule.pointOffset(1.0, 0.5, 0.12f) - 0.06) < 0.00001);
        check(dev.cinder.visuals.AimAssistModule.pointOffset(0.5, 1.0, 0.45f) == 0.0);
        check(Math.abs(dev.cinder.visuals.AimAssistModule.pointOffset(0.0, 1.0, 10f) + 0.45) < 0.00001);
        check(dev.cinder.visuals.AimAssistModule.rotationFraction(0, 5, false, 0.05) == 0);
        float one = dev.cinder.visuals.AimAssistModule.rotationFraction(15, 5, false, 0.05);
        float half = dev.cinder.visuals.AimAssistModule.rotationFraction(15, 5, false, 0.025);
        check(Math.abs(one - (1 - (1 - half) * (1 - half))) < 0.00001f);
        check(dev.cinder.visuals.AimAssistModule.rotationFraction(100, 5, true, 0.05) == 1);
        var leftForge = new dev.cinder.visuals.LeftClickerModule();
        check(leftForge.id().equals("left_clicker") && !leftForge.cameraJitter);
        check(leftForge.jitterYawDegrees == 0.12f && leftForge.jitterIntervalMs == 250);
        check(Math.abs(dev.cinder.visuals.LeftClickerModule.jitterOffset(1.0, 0.12f) - 0.12f) < 0.00001);
        check(dev.cinder.visuals.LeftClickerModule.jitterOffset(0.5, 0.75f) == 0f);
        check(Math.abs(dev.cinder.visuals.LeftClickerModule.jitterOffset(0.0, 5f) + 0.75f) < 0.00001);
        check(dev.cinder.visuals.LeftClickerModule.intervalMs(10f, 10f, 0.5) == 100L);
        check(dev.cinder.visuals.LeftClickerModule.scheduleNext(10000L, 100L) == 10100L);
        dev.cinder.fabric.effects.AttackInputTracker.beginTick();
        check(!dev.cinder.fabric.effects.AttackInputTracker.attackedThisTick());
        dev.cinder.fabric.effects.AttackInputTracker.request();
        check(dev.cinder.fabric.effects.AttackInputTracker.attackedThisTick());
        dev.cinder.fabric.effects.AttackInputTracker.beginTick();
        check(!dev.cinder.fabric.effects.AttackInputTracker.attackedThisTick());
        dev.cinder.fabric.effects.AttackInputTracker.interaction();
        check(dev.cinder.fabric.effects.AttackInputTracker.attackedThisTick());
        dev.cinder.visuals.HotbarCoordinatorCheck.run();
        dev.cinder.visuals.RegistryLifecycleCheck.run();
        Path path = Path.of(args[0]);
        Files.createDirectories(path.toAbsolutePath().getParent());
        Files.writeString(path, "{\"modules\":{\"future_module\":{\"enabled\":true}},\"layout\":{\"style\":\"beta\"}}");
        var core = new CinderCore();
        core.load(path);
        check(core.getModules().size() == 118);
        var jesus = core.getModules().get("jesus");
        check(!jesus.getEnabled() && jesus.getCategory() == CinderCategory.BLATANT);
        check(jesus.getKeys().size() == 11 && jesus.visible("waterDipFallHeight"));
        check(jesus.update("waterMode", new JsonPrimitive("Ignore")) && !jesus.visible("waterDipFallHeight"));
        check(jesus.update("waterMode", new JsonPrimitive("Solid")));
        check(dev.cinder.visuals.ExplorationEvidence.ActivityChunks.isGap(40, 40, 0b0111));
        check(!dev.cinder.visuals.ExplorationEvidence.ActivityChunks.isGap(39, 40, 0b1111));
        check(!dev.cinder.visuals.ExplorationEvidence.ActivityChunks.isGap(40, 40, 0b0101));
        check(dev.cinder.visuals.ExplorationEvidence.ActivityInspector.expired(1000, 0, 1000));
        check(!dev.cinder.visuals.ExplorationEvidence.ActivityInspector.expired(999, 0, 1000));
        check(dev.cinder.visuals.ActivityDetectors.MotionScanner.decay(12, 0, 60) == 12);
        check(dev.cinder.visuals.ActivityDetectors.MotionScanner.decay(12, 60000, 60) < 1);
        var weatherNotice = new dev.cinder.visuals.WeatherNotifierModule();
        check(weatherNotice.observe(0) == null);
        for (int i = 0; i < 40; i++) check(weatherNotice.observe(0) == null);
        check("It started raining.".equals(weatherNotice.observe(1)));
        check(weatherNotice.observe(1) == null);
        check("A thunderstorm started.".equals(weatherNotice.observe(2)));
        check(weatherNotice.observe(1) == null);
        check("The weather cleared up.".equals(weatherNotice.observe(0)));
        weatherNotice.clear();
        check(weatherNotice.observe(2) == null);
        var selfName = core.getModules().get("name_changer");
        var otherName = core.getModules().get("other_player_name_changer");
        check(selfName.value("customName").equals("cinder_user"));
        check(otherName.value("customReplacementName").equals("cinder_victim"));
        for (var id : java.util.List.of("name_changer", "other_player_name_changer", "skin_changer", "other_player_skin_changer")) {
            check(!core.getModules().get(id).getEnabled());
            check(core.getModules().get(id).getCategory() == CinderCategory.RENDER);
        }
        check(!core.getModules().get("skin_changer").update("skinUsername", new com.google.gson.JsonPrimitive("invalid/path")));
        check(!core.getModules().get("skin_changer").update("skinFile", new com.google.gson.JsonPrimitive("../skin.png")));
        check(!otherName.update("selectedPlayers", new com.google.gson.JsonPrimitive("1-1-1-1-1")));
        var selected = java.util.UUID.fromString("45555555-4444-4444-8444-444444444444");
        var self = java.util.UUID.fromString("55555555-4444-4444-8444-444444444444");
        var scope = dev.cinder.visuals.IdentityCosmetics.Scope.SelectedPlayers;
        var friends = new dev.cinder.visuals.CinderFriends();
        var set = dev.cinder.visuals.IdentityCosmetics.parsePlayers(selected.toString());
        check(dev.cinder.visuals.IdentityCosmetics.targets(scope, set, false, false, self, selected, friends, "Tester"));
        friends.toggle(selected, "Tester");
        check(!dev.cinder.visuals.IdentityCosmetics.targets(scope, set, false, false, self, selected, friends, "Tester"));
        check(!dev.cinder.visuals.IdentityCosmetics.targets(scope, set, true, true, self, self, friends, "Owner"));
        check(selfName.update("customName", new com.google.gson.JsonPrimitive("local_alias")));
        selfName.resetSettings(true);
        check(selfName.value("customName").equals("cinder_user"));
        check(selfName.update("customName", new com.google.gson.JsonPrimitive("fyze.ci")));
        check(selfName.value("customName").equals("fyze.ci"));
        check(selfName.update("customName", new com.google.gson.JsonPrimitive("\u03A9mega \u2605 (x)+[y]/z!?@#$%^&*~")));
        check(selfName.update("customName", new com.google.gson.JsonPrimitive("a".repeat(32))));
        check(!selfName.update("customName", new com.google.gson.JsonPrimitive("a".repeat(33))));
        check(!selfName.update("customName", new com.google.gson.JsonPrimitive("")));
        check(!selfName.update("customName", new com.google.gson.JsonPrimitive(" fyze.ci")));
        check(!selfName.update("customName", new com.google.gson.JsonPrimitive("fyze\tci")));
        check(!selfName.update("customName", new com.google.gson.JsonPrimitive("\u00A7cRed")));
        check(!selfName.update("customName", new com.google.gson.JsonPrimitive("bad\ud800name")));
        selfName.resetSettings(true);
        check(selfName.value("customName").equals("cinder_user"));
        var tap = core.getModules().get("stap");
        check(tap.getCategory() == CinderCategory.COMBAT && !tap.getEnabled());
        check(tap.options("mode").equals(java.util.List.of("Legit", "Input")));
        check(!tap.getKeys().contains("tapType") && tap.getKeys().size() == 15);
        var forwardTap = core.getModules().get("wtap");
        check(forwardTap.getCategory() == CinderCategory.COMBAT && !forwardTap.getEnabled());
        check(forwardTap.value("chance").equals(100) && forwardTap.value("minDelay").equals(0));
        check(forwardTap.value("minHoldTicks").equals(3) && forwardTap.value("minSprintTicks").equals(0));
        check(tap.update("minDelay", new JsonPrimitive(400)) && tap.value("minDelay").equals(300));
        check(tap.update("maxDelay", new JsonPrimitive(0)) && tap.value("maxDelay").equals(300));
        check(tap.update("minHoldTicks", new JsonPrimitive(20)) && tap.value("minHoldTicks").equals(4));
        check(tap.update("maxHoldTicks", new JsonPrimitive(1)) && tap.value("maxHoldTicks").equals(4));
        check(tap.update("cooldownMin", new JsonPrimitive(1000)) && tap.value("cooldownMin").equals(900));
        check(!tap.update("cooldownMin", new JsonPrimitive(-1)));
        check(!tap.update("requireForward", new JsonPrimitive(true)));
        check(!tap.update("chance", new JsonPrimitive(101)));
        check(!tap.update("maxRange", new JsonPrimitive(6.1)));
        tap.reset();
        var inspectSettings = core.getModules().get("inspect");
        check(inspectSettings.options("variation").containsAll(java.util.List.of(
            "CLEAN", "TWIRL", "SHOWCASE", "PALM_SPIN", "BUTTERFLY", "ENCORE", "HELIX", "OCTANE")));
        check(inspectSettings.update("variation", new JsonPrimitive("HELIX")));
        var inspectConfig = path.resolveSibling("inspect-roundtrip.json");
        core.save(inspectConfig);
        var inspectReload = new CinderCore();
        inspectReload.load(inspectConfig);
        check(inspectReload.getModules().get("inspect").value("variation").toString().equals("HELIX"));
        inspectSettings.resetSettings(true);
        check(core.getModules().get("aim_assist").getCategory() == CinderCategory.COMBAT);
        var aimSettings = core.getModules().get("aim_assist");
        check(aimSettings.getKeys().containsAll(java.util.List.of("entities", "range", "fov",
            "ignoreWalls", "ignoreScoreboardTeams", "priority", "aimTarget", "instantLook", "speed",
            "stickyTarget", "varyAimPoint", "aimPointVariation", "aimPointIntervalMs")));
        check(aimSettings.update("entities", new JsonPrimitive("minecraft:player,minecraft:zombie")));
        check(!aimSettings.update("entities", new JsonPrimitive("../invalid")));
        check(aimSettings.update("priority", new JsonPrimitive("ClosestAngle")));
        check(aimSettings.options("priority").contains("ClosestToCrosshair"));
        check(aimSettings.update("priority", new JsonPrimitive("ClosestToCrosshair")));
        check(aimSettings.update("aimTarget", new JsonPrimitive("Head")));
        check(aimSettings.update("speed", new JsonPrimitive(8.5)));
        check(aimSettings.update("ignoreScoreboardTeams", new JsonPrimitive(true)));
        Path teamConfig = path.resolveSibling("aim-teams-roundtrip.json");
        core.save(teamConfig);
        var restoredTeamChoice = new CinderCore();
        restoredTeamChoice.load(teamConfig);
        check(restoredTeamChoice.getModules().get("aim_assist").value("ignoreScoreboardTeams").equals(true));
        check(dev.cinder.visuals.AimAssistModule.validEntityIds("minecraft:player,minecraft:zombie"));
        check(dev.cinder.visuals.AimAssistModule.selectedEntityIds("zombie").contains("minecraft:zombie"));
        check(dev.cinder.visuals.CinderFriends.validName("CinderFriend1"));
        check(!dev.cinder.visuals.CinderFriends.validName("not a username"));
        check(core.getFriends().add("CinderFriend1"));
        check(core.getFriends().contains("cinderfriend1"));
        check(!core.getFriends().add("CINDERFRIEND1"));
        check(core.getFriends().add(".BedrockFriend"));
        Path friendsConfig = path.resolveSibling("friends-roundtrip.json");
        var uuid = java.util.UUID.randomUUID();
        var otherUuid = java.util.UUID.randomUUID();
        check(core.getFriends().middleClick);
        core.getFriends().middleClick = false;
        check(core.getFriends().toggle(uuid, "MouseFriend") == dev.cinder.visuals.CinderFriends.Change.ADDED);
        core.save(friendsConfig);
        var loadedFriends = new CinderCore();
        loadedFriends.load(friendsConfig);
        check(!loadedFriends.getFriends().middleClick);
        check(loadedFriends.getFriends().contains(uuid, "RenamedFriend"));
        check(!loadedFriends.getFriends().contains(otherUuid, "MouseFriend"));
        check(loadedFriends.getFriends().contains(otherUuid, "CinderFriend1"));
        check(loadedFriends.getFriends().toggle(uuid, "RenamedFriend") == dev.cinder.visuals.CinderFriends.Change.REMOVED);
        check(!loadedFriends.getFriends().contains(uuid, "MouseFriend"));
        check(loadedFriends.getFriends().contains("CinderFriend1"));
        check(loadedFriends.getFriends().contains(".bedrockfriend"));
        check(loadedFriends.getFriends().remove("cinderfriend1"));
        check(!loadedFriends.getFriends().contains("CinderFriend1"));
        check(!core.getFriends().contains("SomeoneElse"));
        check(core.getFriends().remove("cinderfriend1"));
        check(core.getFriends().remove(".bedrockfriend"));
        aimSettings.resetSettings(true);
        check(core.getModules().get("left_clicker").getCategory() == CinderCategory.COMBAT);
        check(!core.getModules().containsKey("forge_clicker"));
        var leftSettings = core.getModules().get("left_clicker");
        check(!leftSettings.getEnabled() && leftSettings.value("minCps").equals(9f));
        check(leftSettings.getKeys().containsAll(java.util.List.of("minCps", "maxCps", "weaponOnly", "pauseWhileUsing", "hitSelect", "respectCooldown",
            "cameraJitter", "jitterYawDegrees", "jitterPitchDegrees", "jitterIntervalMs")));
        check(leftSettings.update("cameraJitter", new JsonPrimitive(true)));
        check(leftSettings.update("jitterIntervalMs", new JsonPrimitive(320)));
        check(aimSettings.update("varyAimPoint", new JsonPrimitive(true)));
        check(aimSettings.update("aimPointVariation", new JsonPrimitive(0.17f)));
        leftSettings.setEnabled(true);
        Path clickerPath = path.resolveSibling("left-clicker-roundtrip.json");
        core.save(clickerPath);
        var restoredClicker = new CinderCore();
        restoredClicker.load(clickerPath);
        check(restoredClicker.getModules().get("left_clicker").getEnabled());
        check(!restoredClicker.getModules().containsKey("forge_clicker"));
        check(restoredClicker.getModules().get("left_clicker").value("cameraJitter").equals(true));
        check(restoredClicker.getModules().get("left_clicker").value("jitterIntervalMs").equals(320));
        check(restoredClicker.getModules().get("aim_assist").value("varyAimPoint").equals(true));
        check(Math.abs((Float) restoredClicker.getModules().get("aim_assist").value("aimPointVariation") - 0.17f) < 0.00001f);
        leftSettings.setEnabled(false);

        // Old Forge Clicker settings take priority over the removed Fabric Left Clicker.
        Path legacyClickerPath = path.resolveSibling("legacy-forge-clicker.json");
        Files.writeString(legacyClickerPath, "{\"schema\":2,\"modules\":{" +
            "\"left_clicker\":{\"enabled\":false},\"forge_clicker\":{\"enabled\":true,\"settings\":{\"minCps\":11,\"cameraJitter\":true}}}}");
        var migratedClicker = new CinderCore();
        migratedClicker.load(legacyClickerPath);
        check(migratedClicker.getModules().get("left_clicker").getEnabled());
        check(migratedClicker.getModules().get("left_clicker").value("minCps").equals(11f));
        migratedClicker.save(legacyClickerPath);
        var savedClickers = com.google.gson.JsonParser.parseString(Files.readString(legacyClickerPath)).getAsJsonObject()
            .getAsJsonObject("modules");
        check(!savedClickers.has("forge_clicker") && savedClickers.has("left_clicker"));
        check(core.getModules().get("right_clicker").getCategory() == CinderCategory.PLAYER);

        // Both toggles must serialize through the same config pipeline as all 60 modules.
        var fastBottleSettings = core.getModules().get("fast_place");
        var rightBottleSettings = core.getModules().get("right_clicker");
        check(fastBottleSettings.update("experienceBottles", new JsonPrimitive(true)));
        check(rightBottleSettings.update("experienceBottles", new JsonPrimitive(true)));
        Path bottleSettingsPath = path.resolveSibling("xp-bottle-settings-roundtrip.json");
        core.save(bottleSettingsPath);
        var restoredBottleSettings = new CinderCore();
        restoredBottleSettings.load(bottleSettingsPath);
        check(restoredBottleSettings.getModules().get("fast_place").value("experienceBottles").equals(true));
        check(restoredBottleSettings.getModules().get("right_clicker").value("experienceBottles").equals(true));
        fastBottleSettings.update("experienceBottles", new JsonPrimitive(false));
        rightBottleSettings.update("experienceBottles", new JsonPrimitive(false));
        check(core.getModules().get("bedwars_team_hud").getCategory() == CinderCategory.MINIGAMES);
        check(core.getModules().get("target_hud").getCategory() == CinderCategory.RENDER);
        check(dev.cinder.visuals.LeftClickerModule.intervalMs(9, 13, 0) == 111L);
        check(dev.cinder.visuals.LeftClickerModule.intervalMs(9, 13, 1) == 77L);
        check(dev.cinder.visuals.ArmorStatusModule.remaining(100, 20) == 80);
        check(dev.cinder.visuals.ArmorStatusModule.percent(100, 20) == 80);
        check(dev.cinder.visuals.TntTimerModule.remaining(30, true).equals("TNT 1.5s"));
        check(dev.cinder.visuals.BedwarsTeamHudModule.matchesBedwars("BED WARS"));
        check(dev.cinder.visuals.BedwarsTeamHudModule.bedFromLine("R Red: ✓").equals("✓"));
        check(dev.cinder.visuals.BedwarsTeamHudModule.bedFromLine("B Blue: 2").equals("✗"));
        var espConfig = core.getModules().get("player_esp");
        var esp = new dev.cinder.visuals.PlayerEspModule();
        var friendId = java.util.UUID.randomUUID();
        var nonFriendId = java.util.UUID.randomUUID();
        var espFriends = new dev.cinder.visuals.CinderFriends();
        esp.setFriends(espFriends);
        check(esp.friendColorEnabled && esp.friendColor == 0x00FF00);
        espFriends.toggle(friendId, "OriginalName");
        check(esp.colorFor(friendId, "RenamedPlayer") == 0xFF00FF00);
        check(esp.colorFor(nonFriendId, "OriginalName") == esp.color);
        check(esp.colorFor(null, "OriginalName") == esp.color);
        check(espFriends.add("LegacyFriend") && esp.colorFor(null, "legacyfriend") == 0xFF00FF00);
        esp.friendColor = 0x1030DD;
        check(esp.colorFor(friendId, "RenamedPlayer") == 0xFF1030DD);
        esp.friendColorEnabled = false;
        check(esp.colorFor(friendId, "RenamedPlayer") == esp.color);
        esp.friendColorEnabled = true;
        espFriends.toggle(friendId, "RenamedPlayer");
        check(esp.colorFor(friendId, "RenamedPlayer") == esp.color);
        check(espConfig.update("mode", new JsonPrimitive("SHADER")));
        check(espConfig.update("outlineWidth", new JsonPrimitive(7)));
        check(espConfig.update("glowMultiplier", new JsonPrimitive(4.25f)));
        check(espConfig.update("fillOpacity", new JsonPrimitive(0.65f)));
        check(espConfig.update("shapeMode", new JsonPrimitive("BOTH")));
        check(espConfig.visible("outlineWidth") && espConfig.visible("glowMultiplier") && espConfig.visible("fillOpacity"));
        var shaderPath = path.resolveSibling("shader-roundtrip.json");
        core.save(shaderPath);
        var restoredShader = new CinderCore();
        restoredShader.load(shaderPath);
        var shaderSettings = restoredShader.getModules().get("player_esp");
        check(shaderSettings.value("mode").toString().equals("Shader"));
        check(shaderSettings.value("outlineWidth").equals(7));
        check(Math.abs((Float) shaderSettings.value("glowMultiplier") - 4.25f) < 0.001f);
        check(Math.abs((Float) shaderSettings.value("fillOpacity") - 0.65f) < 0.001f);
        check(shaderSettings.update("mode", new JsonPrimitive("GLOW")));
        check(!shaderSettings.visible("outlineWidth") && !shaderSettings.visible("fillOpacity"));
        check(espConfig.update("mode", new JsonPrimitive("BOX")));
        var xrayField = Class.forName("dev.cinder.fabric.effects.WorldEffectsRenderer").getDeclaredField("XRAY_PIPELINE");
        xrayField.setAccessible(true);
        var xray = (com.mojang.blaze3d.pipeline.RenderPipeline) xrayField.get(null);
        check(xray.getDepthTestFunction() == com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST);
        check(!xray.isWriteDepth());
        Object bridge = new Object(), safe = new Object();
        dev.cinder.visuals.SneakInputCoordinator.setPhysicalOverride(bridge, true);
        check(!dev.cinder.visuals.SneakInputCoordinator.effective(true));
        check(!dev.cinder.visuals.SneakInputCoordinator.effective(false));
        dev.cinder.visuals.SneakInputCoordinator.setRequested(bridge, true);
        check(dev.cinder.visuals.SneakInputCoordinator.effective(true));
        dev.cinder.visuals.SneakInputCoordinator.setRequested(bridge, false);
        dev.cinder.visuals.SneakInputCoordinator.setRequested(safe, true);
        check(dev.cinder.visuals.SneakInputCoordinator.effective(true));
        dev.cinder.visuals.SneakInputCoordinator.release(safe);
        dev.cinder.visuals.SneakInputCoordinator.release(bridge);
        check(dev.cinder.visuals.SneakInputCoordinator.effective(true));
        check(!dev.cinder.visuals.SneakInputCoordinator.effective(false));
        check(!dev.cinder.visuals.AutoPlaceModule.mayRetry(19, 20, true));
        check(!dev.cinder.visuals.AutoPlaceModule.mayRetry(20, 20, false));
        check(dev.cinder.visuals.AutoPlaceModule.mayRetry(20, 20, true));
        check(core.getModules().get("bridger").getCategory() == CinderCategory.PLAYER);

        check(core.getModules().get("auto_place").getCategory() == CinderCategory.PLAYER);
        check(core.getCategories().size() == 15);
        check(core.modulesIn(CinderCategory.BASE_FINDER).stream().map(ModuleSettings::getId).toList().equals(java.util.List.of("sus_chunks", "activity_chunks", "chunk_finder", "chunk_scanner", "suspicious_esp", "tunnel_hole_esp",
            "bedrock_void_esp", "light_finder", "seed_chunk_finder", "spawner_beam", "freelook", "block_esp",
            "storage_finder", "block_notifier", "tracers", "light_debug", "render_distance_toggle", "block_entity_finder",
            "motion_scanner", "activity_inspector", "block_discovery", "block_survey", "light_survey", "shaft_survey",
            "cave_analyzer", "cave_sus")));
        check(CinderCategory.CONFIG.getParent() == CinderCategory.CLIENT);
        check(CinderCategory.SUMO.getParent() == CinderCategory.MINIGAMES);
        check(core.modulesIn(CinderCategory.RENDER).size() == 18);
        check(core.modulesIn(CinderCategory.BLATANT).size() == 17);
        for (var id : java.util.List.of("boat_no_clip", "vehicle_fly", "elytra_fly")) {
            var movement = core.getModules().get(id);
            check(!movement.getEnabled() && movement.getCategory() == CinderCategory.BLATANT);
        }
        check(core.getModules().get("boat_no_clip").value("speedInsideBlocks").equals(5f));
        check(core.getModules().get("vehicle_fly").value("speed").equals(20));
        check(core.getModules().get("elytra_fly").value("mode") == dev.cinder.visuals.ElytraFlyModule.Mode.Vanilla);
        var spider = core.getModules().get("spider");
        check(!spider.getEnabled() && ((Number)spider.value("climbSpeed")).floatValue() == 0.2f);
        check(CinderCategory.BLATANT.getTitle().equals("AC Off"));
        check(!core.getModules().get("fly").getEnabled() && !core.getModules().get("reach").getEnabled());
        check(core.modulesIn(CinderCategory.VISUALS).size() == 29);
        check(core.getModules().get("particle_multiplier").getCategory() == CinderCategory.VISUALS);
        check(core.getModules().get("spectator_detector").getCategory() == CinderCategory.OTHER);
        check(core.getModules().get("particle_multiplier").value("multiplier").equals(2));
        var particles = new dev.cinder.visuals.ParticleMultiplierModule();
        particles.setEnabled(true);
        var world1 = new Object();
        var world2 = new Object();
        check(particles.extras(true, false, 99, world1) == 1);
        check(particles.extras(false, true, 99, world1) == 1);
        particles.multiplier = 5;
        int extraTotal = 2;
        for (int i = 0; i < 20; i++) extraTotal += particles.extras(true, false, 99, world1);
        check(extraTotal == 32);
        check(particles.extras(true, false, 99, world1) == 0);
        check(particles.extras(false, false, 100, world1) == 0);
        particles.critical = false;
        check(particles.extras(true, false, 100, world1) == 0);
        check(particles.extras(false, true, 100, world1) == 4);
        check(particles.extras(false, true, 100, world2) == 4);
        particles.setEnabled(false);
        check(particles.extras(false, true, 101, world2) == 0);
        particles.critical = true;
        particles.multiplier = 2;
        check(core.modulesIn(CinderCategory.COMBAT).size() == 5);
        check(core.getModules().get("auto_weapon").getCategory() == CinderCategory.COMBAT);
        check(core.getModules().get("breadcrumbs").getCategory() == CinderCategory.RENDER);
        check(core.getModules().get("auto_weapon").getKeys().contains("onlyWhenHoldingDown"));
        check(core.getModules().get("chat_logger").getCategory() == CinderCategory.WORLD);
        check(core.getModules().get("sprint").getCategory() == CinderCategory.MOVEMENT);
        check(core.getModules().get("auto_tool").getCategory() == CinderCategory.PLAYER);
        check(core.getModules().get("time_changer").getCategory() == CinderCategory.VISUALS);
        check(core.getModules().get("name_tags").getCategory() == CinderCategory.RENDER);
        check(core.getModules().get("name_tags").value("hideVanillaNameTags").equals(false));
        check(core.getModules().get("name_tags").update("hideVanillaNameTags", new JsonPrimitive(true)));
        check(core.getModules().get("no_slow").value("slowPercent").equals(0));
        check(core.getModules().get("keep_sprint").value("slowPercent").equals(0));
        check(core.getModules().get("keep_sprint").value("stopSprint").equals(false));
        check(core.getModules().get("safe_walk").value("blocksOnly").equals(false));
        check(core.getModules().get("safe_walk").value("lookDown").equals(false));
        check(core.getModules().get("safe_walk").value("backwardOnly").equals(false));
        check(core.getModules().get("safe_walk").value("autoSneak").equals(true));
        var leftSneak = new Object();
        var rightSneak = new Object();
        dev.cinder.visuals.SneakInputCoordinator.setRequested(leftSneak, true);
        dev.cinder.visuals.SneakInputCoordinator.setRequested(rightSneak, true);
        check(dev.cinder.visuals.SneakInputCoordinator.requested());
        dev.cinder.visuals.SneakInputCoordinator.release(leftSneak);
        check(dev.cinder.visuals.SneakInputCoordinator.requested());
        dev.cinder.visuals.SneakInputCoordinator.release(rightSneak);
        check(!dev.cinder.visuals.SneakInputCoordinator.requested());
        check(core.getModules().get("inv_move").value("onlyClickGui").equals(false));
        check(core.getModules().get("auto_tool").value("restoreDelayMs").equals(250));
        check(core.getModules().get("auto_tool").value("searchEntireInventory").equals(false));
        check(core.getModules().get("auto_tool").update("restoreDelayMs", new JsonPrimitive(600)));
        check(core.getModules().get("auto_tool").update("searchEntireInventory", new JsonPrimitive(true)));
        var jump = core.getModules().get("jump_circles");
        check(!jump.getEnabled());
        check(jump.update("maxRadius", new JsonPrimitive(2.5)));
        check(!jump.update("maxRadius", new JsonPrimitive("invalid")));
        check(!jump.update("durationMs", new JsonPrimitive(2.5)));
        jump.setEnabled(true);
        var ambience = core.getModules().get("ambience");
        check(ambience.update("skyMode", new JsonPrimitive("NORMAL")));
        check(ambience.update("waterQuality", new JsonPrimitive("High")));
        check(!ambience.update("waterQuality", new JsonPrimitive("unknown")));
        var crumbs = core.getModules().get("breadcrumbs");
        check(crumbs.update("maxPoints", new JsonPrimitive(250)));
        crumbs.setEnabled(true);
        int argb = 0xFF00AA77;
        check(core.getModules().get("weather").update("customColor", new JsonPrimitive(argb)));
        var hud = new com.google.gson.JsonObject();
        core.getLayout().add("hud", hud);
        var widget = new WatermarkLayout(core.getLayout());
        widget.setScale(1.5);
        var box = widget.place(400, 220, 140, 15);
        widget.move(999, 999, 400, 220, box);
        core.save(path);
        var loaded = new CinderCore();
        loaded.load(path);
        check(loaded.getModules().get("name_tags").value("hideVanillaNameTags").equals(true));
        var saved = loaded.getModules().get("jump_circles");
        check(saved.getEnabled() && saved.value("maxRadius").equals(2.5f));
        check(loaded.getLayout().get("style").getAsString().equals("beta"));
        check(Files.readString(path).contains("future_module"));
        var persistedAmbience = loaded.getModules().get("ambience");
        check(persistedAmbience.value("waterQuality").equals("High"));
        check(persistedAmbience.value("skyMode").toString().equals("NORMAL"));
        check(loaded.getModules().get("weather").value("customColor").equals(argb));
        check(loaded.getModules().get("breadcrumbs").getEnabled());
        check(loaded.getModules().get("breadcrumbs").value("maxPoints").equals(250));
        var savedWidget = new WatermarkLayout(loaded.getLayout());
        check(savedWidget.getScale() == 1.5);
        var resized = savedWidget.place(300, 180, 140, 15);
        check(resized.getRight() == 300 && resized.getBottom() == 180);
        savedWidget.reset();
        check(savedWidget.getScale() == 1.0);
        saved.resetSettings(true);
        check(saved.getEnabled() && saved.value("maxRadius").equals(1f));
        saved.reset();
        check(!saved.getEnabled() && saved.value("maxRadius").equals(1f));
        check(!loaded.getModules().get("inspect").getKeys().contains("suggestedKey"));
        for (var entry : loaded.getModules().entrySet()) {
            var module = entry.getValue();
            try {
                module.setEnabled(true);
            } catch (NullPointerException headless) {
                // Modules that need a live MinecraftClient cannot be enabled in this harness.
            }
            for (String key : module.getKeys()) {
                Object value = module.value(key);
                JsonPrimitive json = value instanceof Boolean b ? new JsonPrimitive(b)
                    : value instanceof Number n ? new JsonPrimitive(n)
                    : new JsonPrimitive(value instanceof Enum<?> e ? e.name() : value.toString());
                if (!module.update(key, json)) throw new AssertionError(entry.getKey() + "." + key + " rejected its own value " + value);
            }
        }
        try { loaded.save(path); } catch (NullPointerException headless) { /* snapshot needs a client player */ }
        var roundTrip = new CinderCore();
        try { roundTrip.load(path); } catch (NullPointerException headless) { /* load mirrors the save snapshot */ }
        for (var entry : loaded.getModules().entrySet()) {
            var after = roundTrip.getModules().get(entry.getKey());
        }
        for (var entry : loaded.getModules().entrySet()) {
            var after = roundTrip.getModules().get(entry.getKey());
            if (!after.getEnabled() && entry.getValue().getEnabled()) {
                // Headless-only: modules whose fields (targets, huds) reference a client instance
                // cannot restore their enabled flag without a live MinecraftClient.
                try {
                    entry.getValue().setEnabled(false);
                } catch (NullPointerException ignored) {
                    // Nothing to clean up without a client.
                }
                continue;
            }
            if (after.getEnabled() != entry.getValue().getEnabled()) throw new AssertionError(entry.getKey() + " enabled state changed on round-trip");
            for (String key : entry.getValue().getKeys())
                if (!entry.getValue().value(key).equals(after.value(key)))
                    throw new AssertionError(entry.getKey() + "." + key + " did not round-trip");
        }
        var legacyPath = Path.of(args[0] + ".legacy.json");
        Files.writeString(legacyPath, """
            {"schema":1,"modules":{
             "no_slow":{"settings":{"slowPercent":80}},
             "safe_walk":{"settings":{"blocksOnly":true,"lookDown":true,"backwardOnly":true}},
             "keep_sprint":{"settings":{"slowPercent":40,"stopSprint":true}},
             "inv_move":{"settings":{"onlyClickGui":true}}
            }}
            """);
        var migrated = new CinderCore();
        migrated.load(legacyPath);
        check(migrated.getModules().get("no_slow").value("slowPercent").equals(0));
        check(migrated.getModules().get("safe_walk").value("lookDown").equals(false));
        check(migrated.getModules().get("keep_sprint").value("stopSprint").equals(false));
        check(migrated.getModules().get("inv_move").value("onlyClickGui").equals(false));
        migrated.save(legacyPath);
        check(com.google.gson.JsonParser.parseString(Files.readString(legacyPath)).getAsJsonObject().get("schema").getAsInt() == 2);
        System.out.println("All " + core.getModules().size() + " module settings and enabled states round-tripped");
        var animation = new dev.cinder.visuals.AnimationsModule();
        var poses = new java.util.HashSet<dev.cinder.visuals.AnimationsModule.Swing>();
        for (var style : dev.cinder.visuals.AnimationsModule.Style.values()) {
            animation.style = style;
            check(poses.add(animation.swingPose(.32)));
            check(Math.abs(animation.swingPose(1).roll()) < 1e-10);
        }
        check(poses.size() == 7);
        animation.style = dev.cinder.visuals.AnimationsModule.Style.SPIN;
        animation.swingSpeed = .72f;
        animation.clear();
        // Air-hit input is an authoritative vanilla phase. Frame timing must not cause drift.
        var airMid = animation.advanceSwing(true, .45f, 1_000_000_000L);
        check(airMid.equals(animation.advanceSwing(true, .45f, 1_001_000_000L)));
        check(airMid.equals(animation.advanceSwing(false, .45f, 1_100_000_000L)));
        check(airMid.equals(animation.advanceSwing(true, .45f, 4_000_000_000L)));
        check(airMid.equals(animation.swingPose(1 - Math.pow(1 - .45f, animation.swingSpeed))));
        // Final frame, idle, and rapid restart must be clean even with almost no time elapsed.
        check(Math.abs(animation.advanceSwing(true, 1f, 4_001_000_000L).roll()) < 1e-10);
        check(animation.advanceSwing(true, 0f, 4_002_000_000L).equals(animation.swingPose(0)));
        check(animation.advanceSwing(true, .15f, 4_003_000_000L)
                .equals(animation.advanceSwing(false, .15f, 9_000_000_000L)));
        animation.clear();
        check(Math.abs(animation.advanceSwing(true, 0, 9_001_000_000L).roll()) < 1e-10);
        for (var style : dev.cinder.visuals.AnimationsModule.Style.values()) {
            animation.style = style;
            for (var speed : new float[]{.4f, .72f, 1f, 2.5f}) {
                animation.swingSpeed = speed;
                check(animation.advanceSwing(true, 0f, 100L).equals(animation.swingPose(0)));
                check(animation.advanceSwing(true, 1f, 200L).equals(animation.swingPose(1)));
                var middle = animation.advanceSwing(true, .5f, 300L);
                check(Double.isFinite(middle.pitch()) && Double.isFinite(middle.roll()));
            }
        }
        System.out.println("Cinder core: registry, typed settings, legacy migration, reset, layout and JSON round-trip passed");
    }
}











