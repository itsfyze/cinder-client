package dev.cinder.visuals;

import dev.cinder.basefinding.parity.compat.LegacyBridge;

/**
 * Implementation-derived descriptions for every registered module and setting.
 * Text is written from the actual ported behavior and the 1.5.2 audit, QA and
 * AC-Off matrix records. Null means "not yet documented"; the DocumentationCheck
 * reports coverage so gaps are visible instead of hidden behind placeholder text.
 */
public final class ModuleDescriptions {
    private ModuleDescriptions() {}

    /** Meaningful description for a registered module id, or null when not yet documented. */
    public static String module(String id) {
        return switch (id == null ? "" : id) {
            // Player
            case "auto_jump" -> "Automatically jumps using your normal jump input, with optional cooldown and shift rules.";
            case "auto_tool" -> "Swaps to the fastest held-slot tool for the block you are looking at.";
            case "fast_place" -> "Removes the delay between repeated right-click block placements.";
            case "safe_walk" -> "Stops you walking off edges while moving normally, including while bridging.";
            case "fall_speed" -> "Increases how quickly you fall after leaving the ground.";
            case "bridger" -> "Assists shift-and-place bridging with predictive, original-predictive and legacy timed modes.";
            case "auto_place" -> "Places blocks under your cursor automatically on a configurable delay.";
            case "right_clicker" -> "Right-clicks automatically for you at a configurable rate.";
            // Combat
            case "auto_weapon" -> "Swaps to your strongest weapon before you attack.";
            case "stap" -> "Sprints for a configurable burst before your hits land for extra knockback.";
            case "wtap" -> "Releases and re-presses forward around your hits for the classic W-tap knockback.";
            case "aim_assist" -> "Gently pulls your crosshair toward eligible targets inside your view, with mob scope and key rules.";
            case "left_clicker" -> "Left-clicks automatically for you at a configurable rate.";
            // Render
            case "item_esp" -> "Highlights dropped items through terrain with an outline glow.";
            case "name_tags" -> "Shows enlarged name tags with health and equipment details for nearby players.";
            case "target_renderer" -> "Draws an extra highlight around whatever entity you last hit or target.";
            case "aspect" -> "Locks the world render to a chosen aspect ratio for recording and screenshots.";
            case "breadcrumbs" -> "Leaves a fading trail behind your movement path.";
            case "player_esp" -> "Outlines players through walls with box, wireframe, glow, shader and 2D styles plus friend colors.";
            case "xray" -> "Makes selected ores visible through terrain, with an optional exposed-faces-only rule.";
            case "skin_changer" -> "Replaces your own visible skin with a chosen local PNG.";
            case "other_player_skin_changer" -> "Replaces specific other players' skins with chosen local PNGs.";
            case "name_changer" -> "Changes how your own name is displayed in tags and chat.";
            case "other_player_name_changer" -> "Changes how specific other players' names are displayed.";
            case "target_hud" -> "Shows a HUD card for your current target with their health and name.";
            case "tnt_timer" -> "Displays the fuse countdown above primed TNT.";
            case "armor_status" -> "Lists the armor pieces and durability of nearby players.";
            case "item_alert" -> "Shows a HUD alert when a watched item appears in nearby chat loot or on the ground.";
            case "block_counter" -> "Counts and displays blocks you place or break.";
            case "mace_hud" -> "HUD panel tracking mace readiness, fall distance and related counters.";
            case "trajectory_preview" -> "Draws the predicted arc of thrown items, pearls and other projectiles.";
            // Visuals
            case "ambience" -> "Rewrites world atmosphere: fog, sky, weather and time presentation presets.";
            case "animations" -> "Adjusts first-person hand and item animation speeds and styles.";
            case "back_accessories" -> "Renders a chosen item or block on your back.";
            case "block_effects" -> "Restyles block break and place particles and sounds.";
            case "enchantment_shader" -> "Applies the enchanted glint only to items with enchantments you choose.";
            case "fire" -> "Changes how the on-screen fire overlay is drawn and how far it covers the view.";
            case "hand_shader" -> "Applies a selected shader-style tint to your held items.";
            case "hit_effect" -> "Adds visual feedback where you hit entities or blocks.";
            case "inspect" -> "Opens a full inspection view of the entity or block you are looking at.";
            case "item_physics" -> "Dropped items fall, roll and stack with real-style physics.";
            case "jump_circles" -> "Draws a marker circle where you last landed from a jump.";
            case "kill_effect" -> "Adds a visual effect where entities die.";
            case "no_bounce" -> "Removes the slime block bounce animation from your view.";
            case "projectile_effects" -> "Restyles arrows and other projectiles with trails and impact effects.";
            case "render_optimizer" -> "Skips off-screen and redundant render work to gain FPS.";
            case "shield_effects" -> "Restyles shield blocking with trails and impact effects.";
            case "teleport_effects" -> "Adds portal-style particle effects around teleport travel.";
            case "totem_animation" -> "Changes the totem of undying pop animation.";
            case "trails" -> "Adds colored trails behind players, projectiles and items.";
            case "weather" -> "Overrides the local weather presentation independently of the server.";
            case "particle_multiplier" -> "Scales how many particles effects emit.";
            case "no_hurt_cam" -> "Removes the camera shake when you take damage.";
            case "low_fire" -> "Lowers the on-screen fire overlay so it covers less of the view.";
            case "fullbright" -> "Raises world brightness beyond the normal gamma limit.";
            case "time_changer" -> "Overrides the displayed world time client-side.";
            case "weather_notifier" -> "Notifies you when the local weather changes.";
            case "step_tiles" -> "Animates stepping up slabs and stairs with tile movement.";
            case "clear_view" -> "Removes underwater and weather visual clutter such as fog overlays.";
            case "custom_glint_v2" -> "Recolors the enchantment glint with a chosen color and intensity.";
            // AC Off - local-world modules documented in the 1.5.2 AC-Off matrix
            case "fly" -> "Grants flight in local worlds with velocity and motion modes and configurable speed.";
            case "reach" -> "Extends your block and entity interaction range locally.";
            case "trident_boost" -> "Boosts riptide trident travel locally, including dry riptide without water.";
            case "speed" -> "Raises your movement speed through local attribute modifiers.";
            case "high_jump" -> "Raises your jump height through local attribute modifiers.";
            case "step" -> "Lets you step up full blocks without jumping.";
            case "fast_break" -> "Speeds up block breaking through local mining modifiers.";
            case "no_fall" -> "Removes fall damage in local worlds using local host fall protection.";
            case "fast_use" -> "Removes the delay on repeated item use such as eating and bow drawing.";
            case "spider" -> "Lets you climb walls like a spider while holding forward.";
            case "jesus" -> "Walks on water and other fluids with configurable collision rules.";
            case "boat_no_clip" -> "Lets boats phase through blocks in local worlds.";
            case "vehicle_fly" -> "Grants flight to boats and other vehicles locally.";
            case "elytra_fly" -> "Grants elytra-style flight without wearing elytra, with automatic control options.";
            case "fly_speed" -> "Fine-tunes flight and gliding speeds for the local flight grants.";
            case "entity_speed" -> "Raises mounted and vehicle movement speed.";
            case "no_jump_delay" -> "Removes the vanilla cooldown between consecutive jumps.";
            // World / Client / Other
            case "chat_logger" -> "Opt-in local log of received chat messages for later review.";
            case "coord_snapper" -> "Snaps your displayed coordinates to whole blocks and stable formats.";
            case "fps_optimizer" -> "Applies automatic FPS tweaks when menus or idle states allow it.";
            case "creamy_keys" -> "Draws your live movement keys on the HUD with recorded presets and stereo compatibility.";
            case "animated_typing" -> "Adds an animation to chat typing indicators.";
            case "fake_chat" -> "Adds local-only chat lines for testing HUD layouts.";
            case "spectator_detector" -> "Warns when a listed player is in spectator mode.";
            case "freecam" -> "Detaches your camera to fly freely while your body stays put, with local chunk caching.";
            case "anti_vanish" -> "Reports ordinary invisibility effects on already listed players only; does not detect hidden staff.";
            // Movement
            case "sprint" -> "Keeps you sprinting automatically with configurable stop rules.";
            case "stop_motion" -> "Stops your movement instantly on a configurable key.";
            case "inv_move" -> "Lets you keep moving while inventory screens are open.";
            case "no_slow" -> "Removes slowdowns from using items and similar actions.";
            case "keep_sprint" -> "Keeps your sprint active through attacks and hits.";
            // Minigames
            case "bedwars_team_hud" -> "HUD panel listing Bedwars teams with their live status.";
            // Base Finding
            case "tracers" -> "Draws lines to entities, chests and other targets through terrain.";
            case "freelook" -> "Lets you look around freely without turning your body while the key is held.";
            case "block_entity_finder" -> "Highlights block entities such as chests and spawners through terrain.";
            case "storage_finder" -> "Highlights storage block entities and marks ones you have opened.";
            case "spawner_beam" -> "Draws the marker beam for spawners through terrain.";
            case "block_discovery" -> "Finds and lists blocks matching a chosen filter in loaded chunks.";
            case "block_survey" -> "Surveys loaded chunks for a chosen block and reports density by area.";
            case "light_survey" -> "Surveys loaded chunks for light levels below a threshold.";
            case "shaft_survey" -> "Surveys loaded chunks for vertical shaft-like openings.";
            case "chunk_scanner" -> "Scans loaded chunks against a block filter with live per-chunk results.";
            case "activity_chunks" -> "Scores loaded chunks for player-built activity using evidence heuristics.";
            case "sus_chunks" -> "Flags chunks whose contents look player-placed, with optional server-assisted reports.";
            case "activity_inspector" -> "Inspect a flagged chunk's evidence breakdown in a detail view.";
            case "motion_scanner" -> "Detects entity movement patterns inside loaded chunks.";
            case "suspicious_esp" -> "Highlights chunks matching passive player-detection heuristics.";
            case "seed_chunk_finder" -> "Locates chunks consistent with a supplied world seed's structure placement.";
            case "tunnel_hole_esp" -> "Highlights tunnel and hole openings in loaded terrain.";
            case "block_notifier" -> "Notifies you when watched blocks appear or change in loaded chunks.";
            case "block_esp" -> "Highlights chosen blocks through terrain in loaded chunks.";
            case "light_debug" -> "Draws block light levels for debugging farms and spawns.";
            case "chunk_finder" -> "Outlines loaded chunk boundaries around you.";
            case "bedrock_void_esp" -> "Highlights bedrock void openings and inconsistencies.";
            case "render_distance_toggle" -> "Switches your render distance between two saved values on a key.";
            case "light_finder" -> "Highlights blocks and areas at light levels you choose.";
            case "cave_analyzer" -> "Scans and renders cave wall geometry for loaded chunks with optional seed prediction.";
            case "cave_sus" -> "Flags cave-like volumes and tunnels from loaded chunk data with alert history.";
            default -> null;
        };
    }

    /**
     * Meaningful description for one exposed setting. Serves the new table first,
     * then the existing donor chain (LegacyBridge falls through to
     * DonorMovementModules), then module-local tables such as Freecam's.
     */
    public static String setting(String id, String key) {
        if (id == null || key == null || id.isBlank() || key.isBlank()) return null;
        String own = switch (id + "." + key) {
            // Sus Chunks - SusChunksModule/SusChunks implementation read in 1.5.3
            case "sus_chunks.scanChunks" -> "Scan incoming chunks for activity below the Y limit.";
            case "sus_chunks.belowY" -> "Only count evidence below this Y level.";
            case "sus_chunks.threshold" -> "Minimum evidence score before a chunk is flagged.";
            case "sus_chunks.areaSize" -> "Draw locally flagged chunks as square areas of this radius in chunks (0 = single chunk).";
            case "sus_chunks.serverData" -> "Also show reports from compatible server plugins alongside local scans.";
            case "sus_chunks.bases" -> "Show server-reported bases.";
            case "sus_chunks.bedrockHoles" -> "Show server-reported bedrock holes.";
            case "sus_chunks.protectBases" -> "Show server-reported protected bases.";
            case "sus_chunks.liveActivity" -> "Show server-reported live underground activity.";
            case "sus_chunks.serverArea" -> "Expand each server report into a square area of this radius in chunks.";
            case "sus_chunks.fuzz" -> "Offset server-reported areas by up to this many chunks, stable per area.";
            case "sus_chunks.markerStyle" -> "Marker look: classic chunkfinder squares at a fixed height or themed markers.";
            case "sus_chunks.markerY" -> "Fixed marker height in blocks for the chunkfinder look.";
            case "sus_chunks.baseColor" -> "Marker color for server-reported bases.";
            case "sus_chunks.holeColor" -> "Marker color for bedrock holes.";
            case "sus_chunks.protectColor" -> "Marker color for protected bases.";
            case "sus_chunks.tracers" -> "Draw tracer lines to flagged areas.";
            case "sus_chunks.maxDistance" -> "Hide markers farther than this many chunks from you.";
            case "sus_chunks.theme" -> "Marker color theme; Custom uses the two colors below.";
            case "sus_chunks.mainColor" -> "Primary color for the custom theme.";
            case "sus_chunks.secondColor" -> "Secondary color for the custom theme.";
            case "sus_chunks.shape" -> "Marker shape style.";
            case "sus_chunks.beam" -> "Beam style above flagged chunks.";
            case "sus_chunks.beamHeight" -> "Beam height in blocks.";
            case "sus_chunks.boxHeight" -> "Height of box-shaped markers in blocks.";
            case "sus_chunks.followMyY" -> "Place markers at your current Y level instead of a fixed one.";
            case "sus_chunks.yLevel" -> "Fixed marker Y level when Follow My Y is off.";
            case "sus_chunks.opacity" -> "Marker fill opacity in percent.";
            case "sus_chunks.lineWidth" -> "Outline width for marker lines.";
            case "sus_chunks.animate" -> "Animate marker pulses and beams.";
            case "sus_chunks.labels" -> "Show names and scores above flagged markers.";
            case "sus_chunks.chat" -> "Announce newly flagged areas in chat.";
            case "sus_chunks.sound" -> "Play a sound for newly flagged areas.";
            case "sus_chunks.notifications" -> "Show a HUD notification for newly flagged areas.";
            // Tracers - TracersModule implementation read in 1.5.3
            case "tracers.style" -> "Tracer mode: lines to every target or indicators for entities off screen.";
            case "tracers.origin" -> "Where lines start: screen center or slightly below.";
            case "tracers.throughWalls" -> "Draw tracers through terrain.";
            case "tracers.lineWidth" -> "Line width, 1 to 5.";
            case "tracers.distance" -> "Maximum tracer distance in blocks.";
            case "tracers.color" -> "Base tracer color for players.";
            case "tracers.rainbow" -> "Cycle all tracer colors continuously.";
            case "tracers.redshiftWithDistance" -> "Tint tracers green near you and red far away.";
            case "tracers.target" -> "Point of the target lines aim at: head, body or feet.";
            case "tracers.players" -> "Draw tracers to players.";
            case "tracers.animals" -> "Draw tracers to land animals.";
            case "tracers.animalsColor" -> "Tracer color for land animals.";
            case "tracers.waterAnimals" -> "Draw tracers to water creatures.";
            case "tracers.waterAnimalsColor" -> "Tracer color for water creatures.";
            case "tracers.monsters" -> "Draw tracers to monsters.";
            case "tracers.monstersColor" -> "Tracer color for monsters.";
            case "tracers.ambient" -> "Draw tracers to ambient creatures such as bats.";
            case "tracers.ambientColor" -> "Tracer color for ambient creatures.";
            case "tracers.misc" -> "Draw tracers to all other entities.";
            case "tracers.miscColor" -> "Tracer color for other entities.";
            case "tracers.ignoreSelf" -> "Skip a tracer to your own body in third person or freecam.";
            case "tracers.ignoreFriends" -> "Skip tracers to friends.";
            case "tracers.showInvisible" -> "Draw tracers to invisible entities.";
            case "tracers.stem" -> "Also draw a vertical line along each target's body from feet to head.";
            case "tracers.distanceColors" -> "Tint tracers from green close by to red far away.";
            case "tracers.friendOverride" -> "Keep the friend color even when distance colors are on.";
            case "tracers.friendColor" -> "Tracer color for friends.";
            case "tracers.teamColors" -> "Tint player tracers with their scoreboard team color.";
            case "tracers.distanceOffscreen" -> "Maximum distance in blocks for offscreen indicators.";
            case "tracers.sizeOffscreen" -> "Size of offscreen indicators.";
            case "tracers.blinkOffscreen" -> "Blink offscreen indicators.";
            case "tracers.blinkOffscreenSpeed" -> "Blink speed for offscreen indicators.";
            // Player ESP - PlayerEspModule implementation read in 1.5.3
            case "player_esp.mode" -> "Highlight style: box, wireframe, glow, shader or 2D.";
            case "player_esp.shapeMode" -> "Draw outline lines, side faces or both.";
            case "player_esp.distance" -> "Maximum distance in blocks to highlight players (1-224).";
            case "player_esp.distanceColor" -> "Tint highlights red for players very close to you, fading to your color with distance.";
            case "player_esp.friendColorEnabled" -> "Use a distinct color for friends.";
            case "player_esp.glowMultiplier" -> "Glow strength for the glow style.";
            case "player_esp.invisible" -> "Highlight invisible players.";
            case "player_esp.lineWidth" -> "Outline line width.";
            case "player_esp.outlineWidth" -> "Outline thickness in pixels.";
            case "player_esp.throughWalls" -> "Draw highlights through terrain.";
            case "player_esp.tracers" -> "Draw tracer lines to highlighted players.";
            case "player_esp.showName" -> "Show the player's name above their highlight.";
            case "player_esp.showHealth" -> "Show the player's health above their highlight.";
            case "player_esp.notify" -> "Notify you when a new player enters render distance.";
            case "player_esp.notifyLeave" -> "Notify you when a player leaves render distance.";
            case "player_esp.cooldown" -> "Minimum seconds between alerts for the same player.";
            // Suspicious ESP - SuspiciousESP implementation read in 1.5.3
            case "suspicious_esp.wanderingTraders" -> "Highlight wandering traders.";
            case "suspicious_esp.villagers" -> "Highlight villagers and zombie villagers.";
            case "suspicious_esp.llamas" -> "Highlight llamas.";
            case "suspicious_esp.pillagers" -> "Highlight pillagers.";
            case "suspicious_esp.deepslate" -> "Flag chunks with deepslate inside the Y range; deepslate never generates above Y 8.";
            case "suspicious_esp.rotatedDeepslate" -> "Flag chunks with sideways-placed deepslate inside the Y range.";
            case "suspicious_esp.deepslateMinY" -> "Lower end of the deepslate Y range.";
            case "suspicious_esp.deepslateMaxY" -> "Upper end of the deepslate Y range.";
            case "suspicious_esp.vines" -> "Flag chunks containing vines, twisting vines or weeping vines.";
            case "suspicious_esp.amethyst" -> "Flag chunks containing amethyst clusters.";
            case "suspicious_esp.kelp" -> "Flag chunks with lots of fully grown kelp.";
            case "suspicious_esp.kelpThreshold" -> "Fully grown kelp stalks needed before a chunk is flagged.";
            case "suspicious_esp.shapeMode" -> "Draw outline lines, side faces or both.";
            case "suspicious_esp.tracers" -> "Draw tracer lines to every highlighted entity.";
            case "suspicious_esp.traderColor" -> "Highlight color for wandering traders and pillagers.";
            case "suspicious_esp.traderColorAlpha" -> "Transparency of the trader highlight.";
            case "suspicious_esp.villagerColor" -> "Highlight color for villagers and zombie villagers.";
            case "suspicious_esp.villagerColorAlpha" -> "Transparency of the villager highlight.";
            case "suspicious_esp.llamaColor" -> "Highlight color for llamas.";
            case "suspicious_esp.llamaColorAlpha" -> "Transparency of the llama highlight.";
            case "suspicious_esp.deepslateColor" -> "Highlight color for deepslate chunks.";
            case "suspicious_esp.deepslateColorAlpha" -> "Transparency of the deepslate highlight.";
            case "suspicious_esp.rotatedColor" -> "Highlight color for rotated deepslate.";
            case "suspicious_esp.rotatedColorAlpha" -> "Transparency of the rotated deepslate highlight.";
            case "suspicious_esp.vineColor" -> "Highlight color for vine chunks.";
            case "suspicious_esp.vineColorAlpha" -> "Transparency of the vine highlight.";
            case "suspicious_esp.amethystColor" -> "Highlight color for amethyst clusters.";
            case "suspicious_esp.amethystColorAlpha" -> "Transparency of the amethyst highlight.";
            case "suspicious_esp.kelpColor" -> "Highlight color for kelp chunks.";
            case "suspicious_esp.kelpColorAlpha" -> "Transparency of the kelp highlight.";
            // Elytra fly - ElytraFlyModule + LocalElytraRuntime implementation read in 1.5.3
            case "elytra_fly.mode" -> "Flight style: Vanilla control, Pitch40 straight-line travel or Bounce hopping.";
            case "elytra_fly.acceleration" -> "Build up speed gradually instead of flying at full speed instantly.";
            case "elytra_fly.accelerationStart" -> "Speed the acceleration ramp starts from.";
            case "elytra_fly.accelerationStep" -> "How much speed each acceleration step adds, up to Horizontal Speed.";
            case "elytra_fly.autoHover" -> "Holding jump hovers in place instead of climbing.";
            case "elytra_fly.autoJump" -> "Bounce mode jumps automatically whenever you touch the ground.";
            case "elytra_fly.autoPilot" -> "Fly forward automatically and use fireworks above Minimum Height.";
            case "elytra_fly.crashLookAhead" -> "Blocks ahead scanned for walls when No Crash is on.";
            case "elytra_fly.fallMultiplier" -> "Multiplies your fall speed each tick; lower values fall slower.";
            case "elytra_fly.fireworkDelay" -> "Seconds between autopilot fireworks.";
            case "elytra_fly.horizontalSpeed" -> "Forward flight speed.";
            case "elytra_fly.manualTakeoff" -> "Start gliding yourself with a jump instead of taking off automatically.";
            case "elytra_fly.minimumHeight" -> "Autopilot only uses fireworks above this Y level.";
            case "elytra_fly.noCrash" -> "Stop before gliding into a wall ahead.";
            case "elytra_fly.noUnloadedChunks" -> "Stop before gliding into unloaded chunks.";
            case "elytra_fly.pitch" -> "Pitch to hold when Pitch Lock is on.";
            case "elytra_fly.pitchLock" -> "Hold your view pitch steady while flying.";
            case "elytra_fly.replaceDurability" -> "Swap in a fresh elytra when the worn one reaches this durability.";
            case "elytra_fly.replenishSlot" -> "Inventory slot replacement elytras are pulled from.";
            case "elytra_fly.restart" -> "Automatically start gliding again after it stops.";
            case "elytra_fly.restartDelay" -> "Ticks to wait before restarting the glide.";
            case "elytra_fly.sprintConstantly" -> "Keep sprinting while flying for extra speed.";
            case "elytra_fly.stopInWater" -> "Stop gliding when you touch water.";
            case "elytra_fly.verticalSpeed" -> "Vertical flight speed.";
            case "elytra_fly.yaw" -> "Fixed flight direction used by the Simple yaw lock.";
            case "elytra_fly.yawLock" -> "Direction control: Smart snaps to 45° steps, Simple locks one direction, None follows your view.";
            // Cave analyzer - CaveAnalyzerModule + CaveTracker implementation read in 1.5.3
            case "cave_analyzer.walls" -> "Render cave walls through rock as colored overlays.";
            case "cave_analyzer.wallSource" -> "Wall data source: scan loaded chunks or simulate from a world seed.";
            case "cave_analyzer.worldSeed" -> "World seed used when the wall source is set to seed simulation.";
            case "cave_analyzer.wallBehindRock" -> "Keep wall overlays visible behind solid rock.";
            case "cave_analyzer.wallsFromY" -> "Upper Y level where wall overlays start.";
            case "cave_analyzer.wallsDownToY" -> "Lower Y level where wall overlays stop.";
            case "cave_analyzer.wallAlpha" -> "Wall overlay opacity in percent.";
            case "cave_analyzer.wallRangeChunks" -> "Radius in chunks around you that gets wall overlays.";
            case "cave_analyzer.wallTopColor" -> "Color for the top edge of wall overlays.";
            case "cave_analyzer.wallBottomColor" -> "Color for the bottom edge of wall overlays.";
            case "cave_analyzer.wallFluids" -> "Include fluid surfaces in the wall overlays.";
            case "cave_analyzer.radius" -> "Scan radius in blocks for finding caves.";
            case "cave_analyzer.belowY" -> "Analyzer only works while you are below this Y level.";
            case "cave_analyzer.smallest" -> "Minimum cave rating before a cave is shown.";
            case "cave_analyzer.closestFrom" -> "Cave rating at or above which the accent color is used.";
            case "cave_analyzer.most" -> "Maximum number of caves shown at once, nearest first.";
            case "cave_analyzer.tunnels" -> "Detect player-drilled tunnels.";
            case "cave_analyzer.shortest" -> "Minimum tunnel length in blocks before it is reported.";
            case "cave_analyzer.tunnelChat" -> "Announce detected tunnels in chat.";
            case "cave_analyzer.tunnelPath" -> "Render the path of detected tunnels.";
            case "cave_analyzer.beams" -> "Draw vertical beams above detected caves.";
            case "cave_analyzer.beamRange" -> "Maximum beam distance in blocks.";
            case "cave_analyzer.closestColor" -> "Beam color for the closest or highest-rated cave.";
            case "cave_analyzer.caveColor" -> "Beam color for regular caves.";
            case "cave_analyzer.tunnelColor" -> "Beam color for tunnels.";
            case "cave_analyzer.labels" -> "Show labels above detected caves.";
            case "cave_analyzer.labelRange" -> "Maximum label distance in blocks.";
            case "cave_analyzer.scale" -> "Label text size.";
            case "cave_analyzer.opacity" -> "Overall render opacity in percent.";
            case "cave_analyzer.debug" -> "Push a rate-limited analyzer summary to chat.";
            // Activity chunks - SusChunksModule + ExplorationEvidence implementation read in 1.5.3
            case "activity_chunks.color" -> "Marker color for flagged chunks.";
            case "activity_chunks.colorAlpha" -> "Transparency of the marker color.";
            case "activity_chunks.countAmethyst" -> "Count amethyst clusters as evidence.";
            case "activity_chunks.countBamboo" -> "Count bamboo stalks as evidence.";
            case "activity_chunks.countCactus" -> "Count cacti as evidence.";
            case "activity_chunks.countCaveVines" -> "Count cave vines as evidence.";
            case "activity_chunks.countCocoa" -> "Count cocoa pods as evidence.";
            case "activity_chunks.countCrops" -> "Count planted crops as evidence.";
            case "activity_chunks.countEyeblossoms" -> "Count eyeblossoms as evidence.";
            case "activity_chunks.countIce" -> "Count player-melted ice as evidence.";
            case "activity_chunks.countKelp" -> "Count kelp stalks as evidence.";
            case "activity_chunks.countLeaves" -> "Count player-broken leaf layers as evidence.";
            case "activity_chunks.countNetherWart" -> "Count nether wart as evidence.";
            case "activity_chunks.countPropagules" -> "Count mangrove propagules as evidence.";
            case "activity_chunks.countSnow" -> "Count snow golem or player-placed snow as evidence.";
            case "activity_chunks.countSoil" -> "Count tilled or trampled soil as evidence.";
            case "activity_chunks.countStems" -> "Count pumpkin and melon stems as evidence.";
            case "activity_chunks.countSugarCane" -> "Count sugar cane as evidence.";
            case "activity_chunks.countSweetBerries" -> "Count sweet berry bushes as evidence.";
            case "activity_chunks.countVines" -> "Count vines as evidence.";
            case "activity_chunks.countWeepingVines" -> "Count weeping vines as evidence.";
            case "activity_chunks.customEvidence" -> "Score only the evidence types enabled below; when off every type counts.";
            case "activity_chunks.fillIntensity" -> "Marker fill opacity in percent.";
            case "activity_chunks.followMyHeight" -> "Place markers at your current Y level instead of a fixed one.";
            case "activity_chunks.height" -> "Fixed marker Y level when Follow My Height is off.";
            case "activity_chunks.holeDistance" -> "Blocks around each flag to scan for bedrock holes when Hole Filter is on.";
            case "activity_chunks.holeFilter" -> "Only flag chunks that also contain bedrock holes.";
            case "activity_chunks.sensitivity" -> "Evidence score needed before a chunk is flagged.";
            case "activity_chunks.simulationDistance" -> "Chunk radius around you that gets scanned.";
            // Activity inspector - ActivityInspector implementation read in 1.5.3
            case "activity_inspector.players" -> "List and mark other players around you.";
            case "activity_inspector.ignoreNpcs" -> "Skip players that are not in the tab list, like spawn NPCs.";
            case "activity_inspector.remember" -> "Minutes a player stays in the list after leaving your view.";
            case "activity_inspector.boxes" -> "Draw a box around every player.";
            case "activity_inspector.trails" -> "Draw the line where players walked or flew.";
            case "activity_inspector.trailLength" -> "Seconds of trail that stay visible.";
            case "activity_inspector.lastSeenBeams" -> "Beam where a player was last seen.";
            case "activity_inspector.notifyPlayers" -> "Notify when a player comes into view.";
            case "activity_inspector.playerColor" -> "Color of players.";
            case "activity_inspector.playerColorAlpha" -> "Transparency of the player color.";
            case "activity_inspector.approachingColor" -> "Color of players moving toward you.";
            case "activity_inspector.approachingColorAlpha" -> "Transparency of the approaching color.";
            case "activity_inspector.underground" -> "Track block changes underground to find active areas.";
            case "activity_inspector.belowY" -> "Only block changes below this height count.";
            case "activity_inspector.minHits" -> "Changes an area needs within the window to show up.";
            case "activity_inspector.window" -> "Minutes the block changes are counted for.";
            case "activity_inspector.ownRadius" -> "Ignore chunks this close to you; your own mining counts there.";
            case "activity_inspector.ignoreOwnAreas" -> "Skip areas where you stayed for a while.";
            case "activity_inspector.notifyUnderground" -> "Notify when a new active area is found.";
            case "activity_inspector.squares" -> "Draw colored squares on active chunks.";
            case "activity_inspector.renderY" -> "Height the squares are drawn at.";
            case "activity_inspector.beams" -> "Beam the most active areas.";
            case "activity_inspector.beamCount" -> "How many areas get a beam.";
            case "activity_inspector.lowColor" -> "Color of less active areas.";
            case "activity_inspector.lowColorAlpha" -> "Transparency of the low-activity color.";
            case "activity_inspector.highColor" -> "Color of the most active areas.";
            case "activity_inspector.highColorAlpha" -> "Transparency of the high-activity color.";
            case "activity_inspector.tracer" -> "Draw a line to the player or area you track.";
            // Cave sus - CaveSus implementation read in 1.5.3
            case "cave_sus.belowY" -> "Only scan for activity below this Y level.";
            case "cave_sus.tunnels" -> "Detect straight drilled tunnels.";
            case "cave_sus.wideTunnels" -> "Also match wider 3x3 tunnel profiles.";
            case "cave_sus.minLength" -> "Minimum tunnel length in blocks before it counts.";
            case "cave_sus.shafts" -> "Detect straight vertical shafts.";
            case "cave_sus.minShaft" -> "Minimum shaft depth in blocks before it counts.";
            case "cave_sus.placedBlocks" -> "Detect blocks players placed underground.";
            case "cave_sus.amethyst" -> "Flag geodes whose buds grew into full clusters.";
            case "cave_sus.clusterRatio" -> "Percent of growths that must be full clusters before a geode is flagged.";
            case "cave_sus.dripstone" -> "Detect long dripstone stalactites grown under water.";
            case "cave_sus.dripLength" -> "Minimum dripstone length in blocks before it counts.";
            case "cave_sus.sounds" -> "Track underground sounds as evidence.";
            case "cave_sus.soundTime" -> "Seconds a heard sound stays on the render.";
            case "cave_sus.threshold" -> "Evidence score needed before an area is flagged.";
            case "cave_sus.range" -> "Scan range in chunks around you.";
            case "cave_sus.showSegments" -> "Render tunnel and shaft segment boxes.";
            case "cave_sus.tunnelColor" -> "Color for tunnel and shaft boxes.";
            case "cave_sus.chunkColor" -> "Color for flagged area outlines.";
            case "cave_sus.soundColor" -> "Color for heard-sound pulses.";
            case "cave_sus.opacity" -> "Render opacity in percent.";
            case "cave_sus.labels" -> "Label flagged areas.";
            case "cave_sus.chat" -> "Announce new findings in chat.";
            case "cave_sus.ping" -> "Play a bell sound on new findings.";
            case "cave_sus.rescan" -> "Turn on to forget everything and scan again.";
            case "cave_sus.debug" -> "Push a rate-limited diagnostic summary to chat.";
            // Ambience - AmbienceModule + sky/water renderers read in 1.5.3
            case "ambience.sky" -> "Replace the sky with an animated aurora backdrop.";
            case "ambience.skyMode" -> "Aurora sky or the normal vanilla sky.";
            case "ambience.auroraColors" -> "Aurora colors follow your theme color or a custom palette.";
            case "ambience.skyIntensity" -> "Aurora brightness.";
            case "ambience.skySpeed" -> "Aurora animation speed.";
            case "ambience.skySoftness" -> "How soft and blurred the aurora bands look.";
            case "ambience.skyQuality" -> "Aurora render quality; lower is faster.";
            case "ambience.stars" -> "Star brightness.";
            case "ambience.coverHorizonBand" -> "Extend the sky down to the horizon so no gap shows.";
            case "ambience.customTime" -> "Override the time of day.";
            case "ambience.timeTicks" -> "Time of day in ticks while Custom Time is on.";
            case "ambience.water" -> "Replace water rendering with animated waves.";
            case "ambience.waterWaves" -> "Wave height.";
            case "ambience.waterSpeed" -> "Wave animation speed.";
            case "ambience.waterReflection" -> "Reflection strength on the water surface.";
            case "ambience.waterRefraction" -> "Refraction distortion when looking into water.";
            case "ambience.waterOpacity" -> "Water surface opacity.";
            case "ambience.waterClarity" -> "How clear the water looks from underwater.";
            case "ambience.waterColor" -> "Custom water color; leave at default for natural colors.";
            case "ambience.waterFoam" -> "Foam amount on the water surface.";
            case "ambience.waterQuality" -> "Water render quality; lower is faster.";
            case "ambience.fog" -> "Replace vanilla fog with a custom fog distance.";
            case "ambience.fogStart" -> "Distance where the fog begins.";
            case "ambience.fogEnd" -> "Distance where the fog is fully opaque.";
            // Motion scanner - MotionScanner implementation read in 1.5.3
            case "motion_scanner.memory" -> "Seconds until old activity has faded away.";
            case "motion_scanner.sensitivity" -> "Activity points a chunk needs before it lights up. Lower finds more, higher only shows busy chunks.";
            case "motion_scanner.ignoreNearMe" -> "Activity closer than this many blocks is ignored, so your own building does not count.";
            case "motion_scanner.containers" -> "Track chests, barrels and shulker boxes opening.";
            case "motion_scanner.doors" -> "Track doors, trapdoors and fence gates opening and closing.";
            case "motion_scanner.furnaces" -> "Track furnaces, smokers and blast furnaces turning on.";
            case "motion_scanner.building" -> "Track blocks placed or broken; growing plants, water, lava, fire and leaves are ignored.";
            case "motion_scanner.redstone" -> "Track pistons, lamps, repeaters and other redstone parts switching.";
            case "motion_scanner.entities" -> "Track dropped items, experience, minecarts and TNT showing up.";
            case "motion_scanner.sounds" -> "Track block sounds the server sends, for example someone mining out of sight.";
            case "motion_scanner.notify" -> "Notify when a chunk lights up.";
            case "motion_scanner.cooldown" -> "Seconds before the same chunk can notify again.";
            case "motion_scanner.chat" -> "Also write the find into the chat.";
            case "motion_scanner.color" -> "Color of chunks with some activity.";
            case "motion_scanner.colorAlpha" -> "Transparency of the activity color.";
            case "motion_scanner.busyColor" -> "Color of chunks with a lot of activity.";
            case "motion_scanner.busyAlpha" -> "Transparency of the busy color.";
            case "motion_scanner.labels" -> "Show what happened above every active chunk.";
            case "motion_scanner.beams" -> "Draw a beam above every active chunk.";
            case "motion_scanner.tracers" -> "Draw lines to every active chunk.";
            // Block effects - BlockEffectsModule implementation read in 1.5.3
            case "block_effects.highlight" -> "Draw a glowing ring on the ground where the block event happened.";
            case "block_effects.mining" -> "Show effects while a block is being mined.";
            case "block_effects.breaking" -> "Show effects when a block breaks.";
            case "block_effects.placement" -> "Show effects when a block is placed.";
            case "block_effects.explosions" -> "Show effects at explosion positions.";
            case "block_effects.particles" -> "Emit a particle burst at the block event.";
            case "block_effects.amount" -> "Particles spawned per event.";
            case "block_effects.intensity" -> "Overall effect strength.";
            case "block_effects.duration" -> "How long the particles stay alive.";
            case "block_effects.blockOutline" -> "Draw an outline box around the block.";
            case "block_effects.outlineColor" -> "Outline color when Use Theme Color is off.";
            case "block_effects.useThemeColor" -> "Use your theme color instead of the custom outline color.";
            case "block_effects.outlineWidth" -> "Outline line width.";
            case "block_effects.outlineOpacity" -> "Outline opacity.";
            case "block_effects.fillEnabled" -> "Also fill the block box with a transparent color.";
            case "block_effects.fillOpacity" -> "Fill opacity.";
            case "block_effects.smoothTransition" -> "Fade effects in and out smoothly.";
            // Sprint tap / W tap - shared SprintTapModule implementation read in 1.5.3
            case "stap.mode" -> "Legit sends clean key events, Input drives the input layer directly.";
            case "stap.chance" -> "Percent chance an eligible hit triggers a tap.";
            case "stap.minDelay" -> "Shortest tap delay in milliseconds.";
            case "stap.maxDelay" -> "Longest tap delay in milliseconds.";
            case "stap.minHoldTicks" -> "Fewest ticks the key stays released during a tap.";
            case "stap.maxHoldTicks" -> "Most ticks the key stays released during a tap.";
            case "stap.cooldownMin" -> "Shortest wait between taps in milliseconds.";
            case "stap.cooldownMax" -> "Longest wait between taps in milliseconds.";
            case "stap.maxRange" -> "Maximum distance to your target for a tap to trigger.";
            case "stap.onlyGround" -> "Only tap while standing on the ground.";
            case "stap.onlySprint" -> "Only tap while sprinting.";
            case "stap.requireTargetInFront" -> "Only tap when a target is in front of you.";
            case "stap.targetConeDeg" -> "How wide the in-front target cone is, in degrees.";
            case "stap.minSpeed" -> "Minimum movement speed before taps start.";
            case "stap.minSprintTicks" -> "Ticks of sprinting required before a tap can occur.";
            case "wtap.mode" -> "Legit sends clean key events, Input drives the input layer directly.";
            case "wtap.chance" -> "Percent chance an eligible hit triggers a tap.";
            case "wtap.minDelay" -> "Shortest tap delay in milliseconds.";
            case "wtap.maxDelay" -> "Longest tap delay in milliseconds.";
            case "wtap.minHoldTicks" -> "Fewest ticks the forward key stays released during a tap.";
            case "wtap.maxHoldTicks" -> "Most ticks the forward key stays released during a tap.";
            case "wtap.cooldownMin" -> "Shortest wait between taps in milliseconds.";
            case "wtap.cooldownMax" -> "Longest wait between taps in milliseconds.";
            case "wtap.maxRange" -> "Maximum distance to your target for a tap to trigger.";
            case "wtap.onlyGround" -> "Only tap while standing on the ground.";
            case "wtap.onlySprint" -> "Only tap while sprinting.";
            case "wtap.requireTargetInFront" -> "Only tap when a target is in front of you.";
            case "wtap.targetConeDeg" -> "How wide the in-front target cone is, in degrees.";
            case "wtap.minSpeed" -> "Minimum movement speed before taps start.";
            case "wtap.minSprintTicks" -> "Ticks of sprinting required before a tap can occur.";
            // Bedrock void ESP - BedrockVoidEsp + parity BedrockVoidESP read in 1.5.3
            case "bedrock_void_esp.onlyVoid" -> "Only show holes that drop into the void.";
            case "bedrock_void_esp.netherRoof" -> "Also show holes in the top bedrock layer of the Nether roof.";
            case "bedrock_void_esp.color" -> "Color of the holes.";
            case "bedrock_void_esp.opacity" -> "Hole fill opacity.";
            case "bedrock_void_esp.beam" -> "Beam above the holes so you see them from far away; close holes share one beam.";
            case "bedrock_void_esp.beamHeight" -> "Height of the beam in blocks.";
            case "bedrock_void_esp.throughWalls" -> "Show the holes through blocks.";
            case "bedrock_void_esp.tracers" -> "Draw a line from your crosshair to every hole.";
            case "bedrock_void_esp.notify" -> "Chat message when a new hole is found.";
            case "bedrock_void_esp.shapeMode" -> "Draw outline lines, side faces or both.";
            // Block ESP - parity BlockESP read in 1.5.3
            case "block_esp.blocks" -> "The blocks to highlight.";
            case "block_esp.blockColors" -> "Per-block colors; blocks without one use the main color.";
            case "block_esp.color" -> "Main highlight color for listed blocks.";
            case "block_esp.boxSize" -> "Size of the highlight box around each block.";
            case "block_esp.distanceFade" -> "Fade highlights out with distance.";
            case "block_esp.fillAlpha" -> "Fill opacity of the highlight boxes.";
            case "block_esp.glow" -> "Glow strength around highlighted blocks.";
            case "block_esp.individualBoxes" -> "Draw one box per block instead of merging connected ones.";
            case "block_esp.lineWidth" -> "Outline line width.";
            case "block_esp.range" -> "Maximum distance in blocks to highlight blocks.";
            case "block_esp.revealAnimation" -> "Animate blocks in as they are found.";
            case "block_esp.shapeMode" -> "Draw outline lines, side faces or both.";
            case "block_esp.tracerColors" -> "Per-block tracer colors.";
            case "block_esp.tracers" -> "Draw tracer lines to highlighted blocks.";
            // Aim assist - AimAssistModule (Meteor Rejects adaptation) read in 1.5.3
            case "aim_assist.targetPlayers" -> "Aim at players.";
            case "aim_assist.targetMobs" -> "Aim at mobs.";
            case "aim_assist.entities" -> "Entity IDs to aim at, for example minecraft:player.";
            case "aim_assist.range" -> "Maximum aim distance in blocks.";
            case "aim_assist.fov" -> "Field of view in degrees to search for targets.";
            case "aim_assist.ignoreWalls" -> "Aim at targets through walls.";
            case "aim_assist.ignoreScoreboardTeams" -> "Do not treat scoreboard teams as friendship.";
            case "aim_assist.priority" -> "How the target is picked: health, distance, angle or random.";
            case "aim_assist.aimTarget" -> "Point of the target the aim moves toward: head or body.";
            case "aim_assist.instantLook" -> "Snap to the target instantly instead of smoothing.";
            case "aim_assist.speed" -> "How fast the aim moves toward the target.";
            case "aim_assist.strength" -> "How strongly the aim pulls toward the target.";
            case "aim_assist.onlyWhileHoldingWeapon" -> "Only aim while holding a weapon.";
            case "aim_assist.stickyTarget" -> "Keep aiming at the chosen target until it is gone.";
            case "aim_assist.varyAimPoint" -> "Move the aim point around the target naturally.";
            case "aim_assist.aimPointVariation" -> "How much the aim point varies.";
            case "aim_assist.aimPointIntervalMs" -> "Milliseconds between aim point changes.";
            // Freelook - FreelookModule (SoberClient port) read in 1.5.3
            case "freelook.activationMode" -> "Hold the key to look around or press once to toggle.";
            case "freelook.distance" -> "How far the free camera sits behind you.";
            case "freelook.ignoreWalls" -> "See through blocks while looking around.";
            case "freelook.smoothness" -> "How smoothly the camera moves.";
            case "freelook.animation" -> "Animate returning to your view.";
            // Jesus - JesusModule read in 1.5.3
            case "jesus.waterMode" -> "How water is walked on: solid surface or ignored.";
            case "jesus.powderSnow" -> "Walk on powder snow.";
            case "jesus.dipIfBurning" -> "Dip into the liquid to extinguish burning.";
            case "jesus.dipIfResistant" -> "Dip into liquid you are resistant to.";
            case "jesus.waterDipOnSneak" -> "Sneaking dips you into water.";
            case "jesus.waterDipOnFall" -> "Falling into water dips you to soften the landing.";
            case "jesus.waterDipFallHeight" -> "Fall height in blocks that triggers the water dip.";
            case "jesus.lavaDipOnSneak" -> "Sneaking dips you into lava.";
            case "jesus.lavaDipOnFall" -> "Falling into lava dips you to soften the landing.";
            case "jesus.lavaDipFallHeight" -> "Fall height in blocks that triggers the lava dip.";
            // Fly - FlyModule read in 1.5.3
            case "fly.mode" -> "Flight style: vanilla abilities, granted legacy flight or velocity based.";
            case "fly.horizontalSpeed" -> "Horizontal flight speed.";
            case "fly.verticalSpeed" -> "Vertical flight speed.";
            case "fly.sprintMultiplier" -> "Speed multiplier while sprinting.";
            case "fly.smoothMovement" -> "Smoothly accelerate toward the target speed.";
            case "fly.smoothingStrength" -> "Strength of the speed smoothing.";
            case "fly.autoDisableOnWorldChange" -> "Turn the module off when changing worlds.";
            case "fly.velocityNoSneak" -> "Keep full flight speed while sneaking.";
            // Shield effects - ShieldEffectsModule read in 1.5.3
            case "shield_effects.self" -> "Show shield effects on your own blocks.";
            case "shield_effects.otherPlayers" -> "Show shield effects on other players' blocks.";
            case "shield_effects.blockingSurface" -> "Show the blocking surface on raised shields.";
            case "shield_effects.blockImpacts" -> "Show impact rings where blocks land.";
            case "shield_effects.breakEffects" -> "Show effects when a shield breaks.";
            case "shield_effects.particles" -> "Emit particles on shield events.";
            case "shield_effects.intensity" -> "Overall effect strength.";
            case "shield_effects.duration" -> "How long the effects stay visible.";
            case "shield_effects.distance" -> "Maximum distance in blocks to show effects.";
            // Kill effect - KillEffectModule read in 1.5.3
            case "kill_effect.scope" -> "Show effects for combat kills or all deaths.";
            case "kill_effect.duration" -> "How long the effect plays in seconds.";
            case "kill_effect.size" -> "Effect size.";
            case "kill_effect.particles" -> "Particles spawned per kill.";
            case "kill_effect.soul" -> "Show rising soul petals at the death spot.";
            case "kill_effect.shockwave" -> "Show a shockwave ring at the death spot.";
            // Item physics - ItemPhysicsModule read in 1.5.3
            case "item_physics.physics" -> "Dropped items tumble and drift instead of spinning statically.";
            case "item_physics.landing" -> "Items react when they land.";
            case "item_physics.restingGlow" -> "Resting items keep a soft glow.";
            case "item_physics.pickupEffects" -> "Show an effect when items are picked up.";
            case "item_physics.spinSpeed" -> "How fast items spin.";
            case "item_physics.intensity" -> "Overall physics effect strength.";
            case "item_physics.distance" -> "Maximum distance in blocks for item physics.";
            // Item ESP - ItemEspModule read in 1.5.3
            case "item_esp.scale" -> "Item label size.";
            case "item_esp.maxDistance" -> "Maximum distance in blocks to show items.";
            case "item_esp.limit" -> "Maximum number of items shown.";
            case "item_esp.background" -> "Draw a background panel behind item labels.";
            case "item_esp.customColor" -> "Custom label color.";
            // Item alert - ItemAlertModule read in 1.5.3
            case "item_alert.distance" -> "Radius in blocks that is watched for hotbar changes.";
            case "item_alert.durationMs" -> "How long each alert stays on screen.";
            case "item_alert.onlyThreats" -> "Only alert on threatening item switches.";
            case "item_alert.showPlayer" -> "Show which player switched items.";
            case "item_alert.showItem" -> "Show the item they switched to.";
            // Trails - TrailsModule read in 1.5.3
            case "trails.mode" -> "Trail style: ribbons or dots.";
            case "trails.selfOnly" -> "Only draw your own trails.";
            case "trails.landingRipples" -> "Draw a ripple where players land.";
            case "trails.durationMs" -> "How long trails stay visible.";
            case "trails.size" -> "Trail thickness.";
            case "trails.intensity" -> "Overall trail strength.";
            // Jump circles - JumpCirclesModule read in 1.5.3
            case "jump_circles.selfOnly" -> "Only draw circles for your own landings.";
            case "jump_circles.maxRadius" -> "Circle radius at its widest.";
            case "jump_circles.thickness" -> "Circle line thickness.";
            case "jump_circles.glowDistance" -> "How far the glow reaches around the circle.";
            case "jump_circles.durationMs" -> "How long the circle takes to fade.";
            // Back accessories - BackAccessoriesModule read in 1.5.3
            case "back_accessories.mode" -> "Back accessory style, for example shard wings.";
            case "back_accessories.head" -> "Head accessory, for example a crown.";
            case "back_accessories.oniMask" -> "Show an oni mask on the back.";
            case "back_accessories.replaceElytra" -> "Replace the elytra with the accessory.";
            case "back_accessories.size" -> "Accessory size.";
            case "back_accessories.opacity" -> "Accessory opacity.";
            case "back_accessories.glow" -> "Glow strength on the accessory.";
            case "back_accessories.motion" -> "How much the accessory reacts to movement.";
            // Light finder - parity LightFinder read in 1.5.3
            case "light_finder.maxY" -> "Only show light below this Y level.";
            case "light_finder.minLight" -> "Minimum block light level to show.";
            case "light_finder.range" -> "Horizontal range in chunks.";
            case "light_finder.maxBlocks" -> "Limit of rendered blocks to keep the framerate up.";
            case "light_finder.updateInterval" -> "Ticks between light scans.";
            case "light_finder.shapeMode" -> "How lit blocks are drawn.";
            case "light_finder.dimColor" -> "Color for light level 1.";
            case "light_finder.dimColorAlpha" -> "Transparency of the dim color.";
            case "light_finder.brightColor" -> "Color for light level 15.";
            case "light_finder.brightColorAlpha" -> "Transparency of the bright color.";
            // Render optimizer - RenderOptimizerModule read in 1.5.3
            case "render_optimizer.hurtCam" -> "Disable the hurt camera shake.";
            case "render_optimizer.fire" -> "Disable the fire overlay on screen.";
            case "render_optimizer.particles" -> "Suppress particle rendering.";
            case "render_optimizer.backgroundTint" -> "Disable the liquid background tint.";
            case "render_optimizer.fullBright" -> "Force full brightness without torches.";
            case "render_optimizer.removeWeather" -> "Hide rain and snow.";
            case "render_optimizer.shortenLoadingScreen" -> "Trim the loading screen duration.";
            case "render_optimizer.noScoreboard" -> "Hide the scoreboard sidebar.";
            case "render_optimizer.noTitle" -> "Hide title screen overlays such as the splash text.";
            case "render_optimizer.noHotbarText" -> "Hide the item name text above the hotbar.";
            // Chunk scanner - parity ChunkScannerModule read in 1.5.3
            case "chunk_scanner.advancedScanner" -> "Use the deeper scan pass that reads more block states.";
            case "chunk_scanner.seed" -> "World seed used by the scan simulation.";
            case "chunk_scanner.sensitivity" -> "Stack height sensitivity of the scan.";
            case "chunk_scanner.spreadRadius" -> "Radius the scan spreads over per chunk.";
            case "chunk_scanner.chunkColor" -> "Color of scanned chunk outlines.";
            case "chunk_scanner.chunkAlpha" -> "Transparency of the chunk color.";
            case "chunk_scanner.tracers" -> "Draw tracer lines to flagged chunks.";
            case "chunk_scanner.sound" -> "Play a sound when a chunk is flagged.";
            case "chunk_scanner.notifications" -> "Notify when a chunk is flagged.";
            // Bridger - BridgerModule read in 1.5.3
            case "bridger.countMode" -> "Count blocks from the hotbar or the whole inventory.";
            case "bridger.selection" -> "Which stack of the chosen blocks to bridge with.";
            case "bridger.autoSwitch" -> "Switch to the bridging block automatically.";
            case "bridger.restoreSlot" -> "Return to your previous slot after bridging.";
            case "bridger.showBlockCount" -> "Show how many bridging blocks remain.";
            case "bridger.autoShift" -> "Sneak automatically while bridging.";
            case "bridger.minimumPitch" -> "Minimum view pitch at which bridging activates.";
            case "bridger.maximumPitch" -> "Maximum view pitch at which bridging activates.";
            case "bridger.minShiftMs" -> "Shortest sneak press duration in milliseconds.";
            case "bridger.maxShiftMs" -> "Longest sneak press duration in milliseconds.";
            // Safe walk - SafeWalkModule read in 1.5.3
            case "safe_walk.blocksOnly" -> "Only apply while bridging with blocks.";
            case "safe_walk.lookDown" -> "Only apply while looking down.";
            case "safe_walk.backwardOnly" -> "Only apply while moving backwards.";
            case "safe_walk.minimumPitch" -> "Minimum view pitch for the look-down rule.";
            case "safe_walk.maximumPitch" -> "Maximum view pitch for the look-down rule.";
            case "safe_walk.autoSneak" -> "Visibly crouch when moving past supported ground.";
            // Fire - FireModule read in 1.5.3
            case "fire.mode" -> "Fire render style: normal flames or full inferno.";
            case "fire.height" -> "How far the flames reach up.";
            case "fire.speed" -> "Flame animation speed.";
            case "fire.glow" -> "Glow strength of the flames.";
            case "fire.embers" -> "Ember particle strength.";
            case "fire.heatShimmer" -> "Heat shimmer distortion strength.";
            case "fire.opacity" -> "Flame opacity.";
            case "fire.customColor" -> "Custom flame color; default keeps natural colors.";
            case "fire.quality" -> "Fire render quality; lower is faster.";
            case "fire.range" -> "Maximum distance in blocks at which flames are rendered.";
            // Teleport effects - TeleportEffectsModule read in 1.5.3
            case "teleport_effects.scope" -> "Show effects for all teleports or only your own.";
            case "teleport_effects.departure" -> "Show an effect where the teleport starts.";
            case "teleport_effects.arrival" -> "Show an effect where the teleport lands.";
            case "teleport_effects.pearlAccents" -> "Accent ender pearl teleports differently.";
            case "teleport_effects.particles" -> "Emit particles at teleport points.";
            case "teleport_effects.duration" -> "How long the effects stay visible.";
            case "teleport_effects.size" -> "Effect size.";
            case "teleport_effects.intensity" -> "Overall effect strength.";
            case "teleport_effects.distance" -> "Maximum distance in blocks to show effects.";
            // Trajectory preview - TrajectoryPreviewModule read in 1.5.3
            case "trajectory_preview.enderPearls" -> "Preview ender pearl throws.";
            case "trajectory_preview.experienceBottles" -> "Preview thrown experience bottles.";
            case "trajectory_preview.fishingRods" -> "Preview fishing rod casts.";
            case "trajectory_preview.useThemeColor" -> "Use your theme color instead of the custom path color.";
            case "trajectory_preview.pathColor" -> "Custom path color when Use Theme Color is off.";
            case "trajectory_preview.pathOpacity" -> "Path line opacity.";
            case "trajectory_preview.lineWidth" -> "Path line width.";
            case "trajectory_preview.landingIndicator" -> "Mark where the projectile will land.";
            case "trajectory_preview.maxPreviewDistance" -> "Maximum distance the path is drawn for.";
            // Animated typing - expansion AnimatedTyping settings read in 1.5.3
            case "animated_typing.allTextFields" -> "Also animate search boxes and other text fields, not only the chat.";
            case "animated_typing.pop" -> "New letters grow from slightly small to full size.";
            case "animated_typing.slide" -> "How far new letters slide up into place, in pixels.";
            case "animated_typing.smoothCursor" -> "The text cursor glides to its new spot instead of jumping.";
            case "animated_typing.speed" -> "How long a new letter takes to appear, in milliseconds.";
            case "animated_typing.wave" -> "Pasted text and chat history roll in letter by letter instead of all at once.";
            // Armor status - ArmorStatusModule read in 1.5.3
            case "armor_status.scale" -> "Armor HUD size.";
            case "armor_status.showDurability" -> "Show the durability number on each armor piece.";
            case "armor_status.showHand" -> "Also show the held item.";
            case "armor_status.showPercent" -> "Show durability as a percentage.";
            case "armor_status.x" -> "HUD position from the left of the screen.";
            case "armor_status.y" -> "HUD position from the top of the screen.";
            // Aspect - AspectModule read in 1.5.3
            case "aspect.ratio" -> "The aspect ratio the game view is stretched to.";
            // Auto jump - AutoJumpModule read in 1.5.3
            case "auto_jump.cooldownTicks" -> "Ticks between jumps.";
            // Auto place - AutoPlaceModule read in 1.5.3
            case "auto_place.holdRight" -> "Keep the right click held for continuous placing.";
            case "auto_place.topAndBottom" -> "Also place on the top and bottom faces.";
            // Auto tool - AutoToolModule read in 1.5.3
            case "auto_tool.maxDelayMs" -> "Longest tool switch delay in milliseconds.";
            case "auto_tool.restoreDelayMs" -> "Milliseconds to wait before restoring your previous slot.";
            case "auto_tool.restorePreviousSlot" -> "Return to your previous slot after mining.";
            case "auto_tool.searchEntireInventory" -> "Search the whole inventory instead of only the hotbar.";
            // Auto weapon - AutoWeaponModule read in 1.5.3
            case "auto_weapon.onlyWhenHoldingDown" -> "Only switch while the attack key is held down.";
            case "auto_weapon.restorePreviousSlot" -> "Return to your previous slot after attacking.";
            // Bedwars team HUD - BedwarsTeamHudModule read in 1.5.3
            case "bedwars_team_hud.background" -> "Draw a background panel behind the HUD.";
            case "bedwars_team_hud.onlyBedwars" -> "Only activate when a BedWars sidebar is detected.";
            case "bedwars_team_hud.scale" -> "HUD size.";
            case "bedwars_team_hud.showBedStatus" -> "Show each team's bed status; unknown beds are never guessed.";
            case "bedwars_team_hud.showTeamCount" -> "Show the number of players per team.";
            case "bedwars_team_hud.x" -> "HUD position from the left of the screen.";
            case "bedwars_team_hud.y" -> "HUD position from the top of the screen.";
            // Block counter - BlockCounterModule read in 1.5.3
            case "block_counter.includeInventory" -> "Count blocks from the whole inventory, not just the hotbar.";
            case "block_counter.nearCrosshair" -> "Show the counter near the crosshair.";
            case "block_counter.showStackCount" -> "Show the number of stacks as well as blocks.";
            case "block_counter.x" -> "HUD position from the left of the screen.";
            case "block_counter.y" -> "HUD position from the top of the screen.";
            // Block discovery - BaseFinderModule.BlockDiscoveryModule read in 1.5.3
            case "block_discovery.blockFilter" -> "Which blocks are reported: ores, building blocks or hives.";
            case "block_discovery.notificationIntervalTicks" -> "Ticks between find notifications.";
            case "block_discovery.notifySpawners" -> "Report found spawners.";
            case "block_discovery.notifyStorage" -> "Report found storage containers.";
            case "block_discovery.surveyChunksPerTick" -> "Chunks scanned per tick.";
            // Block notifier - parity BlockNotifier read in 1.5.3
            case "block_notifier.blocks" -> "The blocks to watch for.";
            case "block_notifier.chat" -> "Also write the find into the chat.";
            case "block_notifier.minCount" -> "Blocks of one type needed in a chunk before you get notified.";
            case "block_notifier.placed" -> "Also notify when a picked block gets placed near you.";
            case "block_notifier.shapeMode" -> "Draw outline lines, side faces or both.";
            // Block / light / shaft survey - BaseFinderModule.Survey read in 1.5.3
            case "block_survey.color" -> "Color of the survey highlights.";
            case "block_survey.range" -> "Maximum search range in blocks.";
            case "block_survey.throughWalls" -> "Show highlights through blocks.";
            // Breadcrumbs - BreadcrumbsModule read in 1.5.3
            case "breadcrumbs.color" -> "Trail color.";
            case "breadcrumbs.fade" -> "Fade old trail points out.";
            case "breadcrumbs.fadeTime" -> "Seconds a trail point stays before fading.";
            case "breadcrumbs.lineWidth" -> "Trail line width.";
            case "breadcrumbs.maxPoints" -> "Maximum number of trail points kept.";
            // Chunk finder - LoadedChunkDetectors.ChunkFinder read in 1.5.3
            case "chunk_finder.beam" -> "Show a beam above each found chunk.";
            case "chunk_finder.color" -> "Chunk highlight color.";
            case "chunk_finder.colorAlpha" -> "Transparency of the chunk color.";
            case "chunk_finder.mergeRadius" -> "Nearby found chunks merge into one highlight.";
            case "chunk_finder.notifications" -> "Notify when a new chunk is found.";
            // Clear view - ExpansionModules.View read in 1.5.3
            case "clear_view.clearLava" -> "Reduce how much lava blocks your view.";
            case "clear_view.clearWater" -> "Reduce how much water blocks your view.";
            case "clear_view.noRain" -> "Hide weather particles such as rain and snow.";
            // Creamy keys - ExpansionModules.Keys read in 1.5.3
            case "creamy_keys.cooldown" -> "Minimum milliseconds between key sounds.";
            case "creamy_keys.inGame" -> "Play key sounds during gameplay.";
            case "creamy_keys.keySound" -> "Keyboard sound pack that plays on each press.";
            case "creamy_keys.mouse" -> "Also play sounds for mouse clicks.";
            case "creamy_keys.movementKeys" -> "Also play sounds for movement keys.";
            case "creamy_keys.releaseSound" -> "Also play a sound on key release.";
            case "creamy_keys.volume" -> "Key sound volume.";
            // Elytra fly pitch-40 window - ElytraFlyModule + LocalElytraRuntime read in 1.5.3
            case "elytra_fly.pitch40LowerBounds" -> "Lowest Y level of the pitch-40 flight window; the dive ends here.";
            case "elytra_fly.pitch40UpperBounds" -> "Highest Y level of the pitch-40 flight window; the dive starts above this.";
            case "elytra_fly.pitch40RotateSpeedUp" -> "How fast the view rises out of the dive.";
            case "elytra_fly.pitch40RotateSpeedDown" -> "How fast the view returns to the dive angle.";
            // Enchantment shader - EnchantmentShaderModule read in 1.5.3
            case "enchantment_shader.customColor" -> "Custom shader color.";
            case "enchantment_shader.intensity" -> "Shader intensity.";
            case "enchantment_shader.mode" -> "Shader style: plasma or normal.";
            case "enchantment_shader.scale" -> "Shader pattern scale.";
            case "enchantment_shader.speed" -> "Shader animation speed.";
            // Fall speed - FallSpeedModule read in 1.5.3
            case "fall_speed.disableXZMotion" -> "Also stop horizontal movement while falling.";
            case "fall_speed.motion" -> "Maximum falling speed.";
            // Fast place - FastPlaceModule read in 1.5.3
            case "fast_place.blocksOnly" -> "Only speed up placing blocks.";
            case "fast_place.delayTicks" -> "Ticks between block placements.";
            case "fast_place.experienceBottles" -> "Also speed up throwing experience bottles.";
            case "fast_place.projectileDelayTicks" -> "Ticks between projectile throws.";
            case "fast_place.separateProjectileDelay" -> "Use a separate delay for projectiles.";
            // Fast use - FastUseModule read in 1.5.3
            case "fast_use.mode" -> "Apply to all usable items or only experience bottles.";
            // FPS optimizer - FpsOptimizer read in 1.5.3
            case "fps_optimizer.frustumCulling" -> "Skip rendering what the camera cannot see.";
            case "fps_optimizer.lowEndMode" -> "Aggressive low-end rendering profile.";
            case "fps_optimizer.optimizeClient" -> "Enable the client-side optimization pass.";
            case "fps_optimizer.optimizeEffects" -> "Optimize Cinder's visual effects rendering.";
            case "fps_optimizer.scanBudgetMs" -> "Milliseconds per frame the scan pass may use.";
            // Fullbright - FullbrightModule read in 1.5.3
            case "fullbright.mode" -> "Full brightness method: gamma boost or night vision.";
            // High jump - LocalAttributeModules read in 1.5.3
            case "high_jump.multiplier" -> "Jump height multiplier.";
            // Hit effect - HitEffectModule read in 1.5.3
            case "hit_effect.amount" -> "Particles per hit.";
            case "hit_effect.lifespanTicks" -> "How long hit particles live, in ticks.";
            case "hit_effect.physics" -> "Particles fall with gravity.";
            case "hit_effect.totemPop" -> "Extra totem-style burst on hits.";
            // Inspect - InspectModule read in 1.5.3
            case "inspect.hand" -> "Which hand performs the inspect animation.";
            case "inspect.speed" -> "Inspect animation speed.";
            case "inspect.toggle" -> "The inspect pose toggles on and off with each press.";
            case "inspect.variation" -> "Inspect animation variant, from random to named flourishes.";
            // Inv move - InvMoveModule read in 1.5.3
            case "inv_move.onlyClickGui" -> "Only allow movement while the Cinder GUI is open.";
            // Jesus lava mode - JesusModule read in 1.5.3
            case "jesus.lavaMode" -> "How lava is walked on: solid surface or ignored.";
            // Keep sprint - KeepSprintModule read in 1.5.3
            case "keep_sprint.slowPercent" -> "Percentage of normal slowdown kept after hitting.";
            case "keep_sprint.stopSprint" -> "Stop sprinting after you hit.";
            // Light debug - parity LightEsp read in 1.5.3
            case "light_debug.color" -> "Highlight color.";
            case "light_debug.denoise" -> "Filter out single-block light noise.";
            case "light_debug.fillOpacity" -> "Fill opacity of the highlights.";
            case "light_debug.minLight" -> "Minimum light level to show.";
            case "light_debug.renderRadius" -> "Radius of the light scan.";
            case "light_debug.shapeMode" -> "Draw outline lines, side faces or both.";
            // Light / shaft survey - BaseFinderModule.Survey read in 1.5.3
            case "light_survey.color" -> "Color of the survey highlights.";
            case "light_survey.range" -> "Maximum search range in blocks.";
            case "light_survey.throughWalls" -> "Show highlights through blocks.";
            // Low fire - LowFireModule read in 1.5.3
            case "low_fire.customLowering" -> "Custom fire lowering amount.";
            case "low_fire.heightPreset" -> "Fire height preset: vanilla, low, very low or custom.";
            case "low_fire.opacity" -> "Fire overlay opacity.";
            // Mace HUD - MaceHudModule read in 1.5.3
            case "mace_hud.background" -> "Draw a background panel behind the HUD.";
            case "mace_hud.hudColor" -> "HUD accent color.";
            case "mace_hud.onlyShowWhileHoldingMace" -> "Only show the HUD while holding a mace.";
            case "mace_hud.scale" -> "HUD size.";
            case "mace_hud.showCooldown" -> "Show the mace cooldown.";
            case "mace_hud.showFallDistance" -> "Show your fall distance.";
            case "mace_hud.showSmashReadiness" -> "Show when a smash hit is ready.";
            case "mace_hud.useThemeColor" -> "Use your theme color instead of the custom HUD color.";
            // Name changer - NameChangerModule read in 1.5.3
            case "name_changer.chat" -> "Use the custom name in chat.";
            case "name_changer.customName" -> "The custom name shown.";
            case "name_changer.hideOriginalName" -> "Hide the original name everywhere it is replaced.";
            case "name_changer.hud" -> "Use the custom name on the HUD.";
            case "name_changer.nametags" -> "Use the custom name on nametags.";
            case "name_changer.scoreboards" -> "Use the custom name on scoreboards.";
            case "name_changer.tabList" -> "Use the custom name in the tab list.";
            // No slow - NoSlowModule read in 1.5.3
            case "no_slow.slowPercent" -> "Percentage of normal movement speed kept while using items.";
            // Other player name changer - OtherPlayerNameChangerModule read in 1.5.3
            case "other_player_name_changer.applyTo" -> "Which players get renamed.";
            case "other_player_name_changer.chat" -> "Use the replacement name in chat.";
            case "other_player_name_changer.customReplacementName" -> "The replacement name.";
            case "other_player_name_changer.hud" -> "Use the replacement name on the HUD.";
            case "other_player_name_changer.includeFriends" -> "Also rename friends.";
            case "other_player_name_changer.includeSelf" -> "Also rename yourself.";
            case "other_player_name_changer.nametags" -> "Use the replacement name on nametags.";
            case "other_player_name_changer.scoreboards" -> "Use the replacement name on scoreboards.";
            case "other_player_name_changer.selectedPlayers" -> "Specific players to rename.";
            case "other_player_name_changer.tabList" -> "Use the replacement name in the tab list.";
            // Other player skin changer - OtherPlayerSkinChangerModule read in 1.5.3
            case "other_player_skin_changer.applyTo" -> "Which players get the replacement skin.";
            case "other_player_skin_changer.includeFriends" -> "Also reskin friends.";
            case "other_player_skin_changer.includeSelf" -> "Also reskin yourself.";
            case "other_player_skin_changer.model" -> "Skin model override.";
            case "other_player_skin_changer.replacementSkinUsername" -> "Username whose skin is used.";
            case "other_player_skin_changer.selectedPlayers" -> "Specific players to reskin.";
            // Particle multiplier - ParticleMultiplierModule read in 1.5.3
            case "particle_multiplier.critical" -> "Multiply critical hit particles.";
            case "particle_multiplier.enchanted" -> "Multiply enchanted hit particles.";
            case "particle_multiplier.multiplier" -> "How many extra copies of each particle spawn.";
            // Reach - ReachModule read in 1.5.3
            case "reach.blockInteractionDistance" -> "Block interaction reach in blocks.";
            case "reach.displayConfiguredDistance" -> "Show the configured reach instead of the vanilla value.";
            case "reach.entityInteractionDistance" -> "Entity interaction reach in blocks.";
            // Render distance toggle - RenderDistanceToggle read in 1.5.3
            case "render_distance_toggle.lowDistance" -> "Render distance used while you are below the Y threshold.";
            case "render_distance_toggle.resetY" -> "Y level at or below which the render distance is reduced.";
            // Right clicker - RightClickerModule read in 1.5.3
            case "right_clicker.allowBow" -> "Allow using bows.";
            case "right_clicker.allowEat" -> "Allow eating food.";
            case "right_clicker.experienceBottles" -> "Also click with experience bottles.";
            case "right_clicker.ignoreRods" -> "Never click with fishing rods.";
            case "right_clicker.maxCps" -> "Highest clicks per second.";
            case "right_clicker.minCps" -> "Lowest clicks per second.";
            case "right_clicker.noBlockSword" -> "Never click while holding a sword.";
            case "right_clicker.onlyBlocks" -> "Only click while holding blocks.";
            case "right_clicker.preferFastPlace" -> "Prefer Fast Place timings when it is enabled.";
            case "right_clicker.rightClickDelayMs" -> "Base delay between right clicks in milliseconds.";
            // Seed chunk finder - parity SeedChunkFinder read in 1.5.3
            case "seed_chunk_finder.color" -> "Color of suspicious chunk markers.";
            case "seed_chunk_finder.colorAlpha" -> "Transparency of the marker color.";
            case "seed_chunk_finder.notify" -> "Notify with the coordinates of new suspicious chunks.";
            case "seed_chunk_finder.renderY" -> "Y level the chunk markers are drawn at.";
            case "seed_chunk_finder.seed" -> "Seed used by the chunk simulation.";
            case "seed_chunk_finder.shapeMode" -> "Draw outline lines, side faces or both.";
            // Shaft survey - BaseFinderModule.Survey read in 1.5.3
            case "shaft_survey.color" -> "Color of the survey highlights.";
            case "shaft_survey.range" -> "Maximum search range in blocks.";
            case "shaft_survey.throughWalls" -> "Show highlights through blocks.";
            // Skin changer - SkinChangerModule read in 1.5.3
            case "skin_changer.model" -> "Skin model override.";
            case "skin_changer.skinFile" -> "Path to a local PNG skin file.";
            case "skin_changer.skinSource" -> "Load the skin from a username or a local PNG.";
            case "skin_changer.skinUsername" -> "Username whose skin is used.";
            // Spawner beam alpha - parity SpawnerBeam read in 1.5.3
            case "spawner_beam.colorAlpha" -> "Transparency of the beam color.";
            // Speed - LocalAttributeModules read in 1.5.3
            case "speed.multiplier" -> "Speed multiplier.";
            // Spider - SpiderModule read in 1.5.3
            case "spider.climbSpeed" -> "Climbing speed.";
            // Sprint - SprintModule read in 1.5.3
            case "sprint.allDirections" -> "Sprint in every direction, not only forward.";
            case "sprint.ignoreBlindness" -> "Keep sprinting while blind.";
            // Step - LocalAttributeModules read in 1.5.3
            case "step.multiplier" -> "Step height multiplier.";
            // Step tiles - ExpansionModules.Tiles read in 1.5.3
            case "step_tiles.color" -> "Tile color.";
            case "step_tiles.colorAlpha" -> "Transparency of the tile color.";
            case "step_tiles.colorMode" -> "Tile colors follow your theme or a custom color.";
            case "step_tiles.duration" -> "How long tiles stay visible, in milliseconds.";
            case "step_tiles.fill" -> "Fill the tiles instead of outlines only.";
            case "step_tiles.others" -> "Also show tiles for other players.";
            // Stop motion - StopMotionModule read in 1.5.3
            case "stop_motion.stopX" -> "Also freeze movement on the X axis.";
            case "stop_motion.stopY" -> "Also freeze vertical movement.";
            case "stop_motion.stopZ" -> "Also freeze movement on the Z axis.";
            // Target renderer - TargetRendererModule read in 1.5.3
            case "target_renderer.intensity" -> "Effect intensity.";
            case "target_renderer.mode" -> "Target highlight style.";
            case "target_renderer.size" -> "Effect size.";
            case "target_renderer.speed" -> "Animation speed.";
            case "target_renderer.trailLength" -> "How long the trail behind the target stays.";
            // Time changer - TimeChangerModule read in 1.5.3
            case "time_changer.customTime" -> "Custom world time when the preset is custom.";
            case "time_changer.preset" -> "Sky time preset: sunrise, day, sunset, night, midnight or custom.";
            case "time_changer.smoothTransitions" -> "Smoothly blend time changes.";
            // TNT timer - TntTimerModule read in 1.5.3
            case "tnt_timer.distance" -> "Maximum distance in blocks to show timers.";
            case "tnt_timer.scale" -> "Timer text size.";
            case "tnt_timer.seconds" -> "Show the countdown in seconds.";
            case "tnt_timer.warningColor" -> "Turn the timer to a warning color as detonation nears.";
            // Totem animation - TotemAnimationModule read in 1.5.3
            case "totem_animation.speed" -> "Totem pop animation speed.";
            // Trident boost - TridentBoostModule read in 1.5.3
            case "trident_boost.boost" -> "Riptide boost strength.";
            // Vehicle fly - VehicleFlyModule read in 1.5.3
            case "vehicle_fly.allVehicles" -> "Apply to all vehicles instead of only boats.";
            case "vehicle_fly.faceLookDirection" -> "Move the vehicle toward where you look.";
            // Weather notifier - WeatherNotifierModule read in 1.5.3
            case "weather_notifier.clear" -> "Notify when the weather clears.";
            case "weather_notifier.rain" -> "Notify when rain starts.";
            case "weather_notifier.thunder" -> "Notify when thunder starts.";
            // Target HUD - TargetHudModule read in 1.5.3
            case "target_hud.style" -> "HUD look: Cinder, Compact or Classic.";
            case "target_hud.x" -> "HUD position from the left of the screen.";
            case "target_hud.y" -> "HUD position from the top of the screen.";
            case "target_hud.hudScale" -> "HUD size.";
            case "target_hud.backgroundOpacity" -> "Background panel opacity.";
            case "target_hud.animationSpeed" -> "How fast the health bar animates.";
            case "target_hud.fadeTimeSeconds" -> "Seconds the HUD stays after the fight ends.";
            case "target_hud.showHead" -> "Show the target's head icon.";
            case "target_hud.showHealth" -> "Show the target's health bar.";
            case "target_hud.showDistance" -> "Show the distance to the target.";
            case "target_hud.showArmor" -> "Show the target's armor value.";
            case "target_hud.preview" -> "Show a live preview of the HUD without a target.";
            // Tunnel hole ESP - parity TunnelHoleESP read in 1.5.3
            case "tunnel_hole_esp.holes1x1" -> "Show 1x1 shafts dug into tunnel floors.";
            case "tunnel_hole_esp.holes3x1" -> "Show 3x1 shafts dug into tunnel floors.";
            case "tunnel_hole_esp.minDepth" -> "Minimum shaft depth before it is shown.";
            case "tunnel_hole_esp.shapeMode" -> "Draw outline lines, side faces or both.";
            case "tunnel_hole_esp.color1x1" -> "Color of 1x1 shafts.";
            case "tunnel_hole_esp.color1x1Alpha" -> "Transparency of the 1x1 color.";
            case "tunnel_hole_esp.color3x1" -> "Color of 3x1 shafts.";
            case "tunnel_hole_esp.color3x1Alpha" -> "Transparency of the 3x1 color.";
            // Custom glint v2 - ExpansionModules.Glint + CustomGlint read in 1.5.3
            case "custom_glint_v2.glint" -> "Glint style preset, from Vanilla to themed animated glints.";
            case "custom_glint_v2.glintSpeed" -> "Glint animation speed.";
            case "custom_glint_v2.glintStrength" -> "Glint intensity.";
            case "custom_glint_v2.itemColor" -> "Custom aura color when Match Sky is off.";
            case "custom_glint_v2.itemColorAlpha" -> "Transparency of the custom aura color.";
            case "custom_glint_v2.itemWidth" -> "Aura outline thickness.";
            case "custom_glint_v2.itemGlow" -> "Glow strength around the aura.";
            case "custom_glint_v2.itemAura" -> "Glowing outline around the item in your hand.";
            case "custom_glint_v2.itemRainbow" -> "Cycle the aura color continuously.";
            case "custom_glint_v2.fullItemCover" -> "Cover the whole held item with the glint color.";
            case "custom_glint_v2.fullArmorCover" -> "Cover the whole armor with the glint color.";
            case "custom_glint_v2.matchSky" -> "Use the theme accent with the supported Aurora sky instead of the custom color.";
            // Left clicker - LeftClickerModule read in 1.5.3
            case "left_clicker.minCps" -> "Lowest clicks per second.";
            case "left_clicker.maxCps" -> "Highest clicks per second.";
            case "left_clicker.weaponOnly" -> "Only click while holding a weapon.";
            case "left_clicker.pauseWhileUsing" -> "Pause clicking while you are using an item.";
            case "left_clicker.hitSelect" -> "Only click when the hit would register with hit select.";
            case "left_clicker.hitSelectHurtTick" -> "Hurt tick used for the hit-select window.";
            case "left_clicker.respectCooldown" -> "Respect the attack cooldown so hits keep full damage.";
            case "left_clicker.cameraJitter" -> "Add small camera jitter while clicking.";
            case "left_clicker.jitterIntervalMs" -> "Milliseconds between jitter updates.";
            case "left_clicker.jitterYawDegrees" -> "Jitter amount on the yaw axis.";
            case "left_clicker.jitterPitchDegrees" -> "Jitter amount on the pitch axis.";
            // Hand shader - HandShaderModule read in 1.5.3
            case "hand_shader.mode" -> "Shader style for the held item.";
            case "hand_shader.swingTrails" -> "Leave a trail behind item swings.";
            case "hand_shader.trailLength" -> "How long the swing trail stays visible.";
            case "hand_shader.trailWidth" -> "Width of the swing trail.";
            case "hand_shader.trailOpacity" -> "Opacity of the swing trail.";
            case "hand_shader.radius" -> "Shader radius around the held item.";
            case "hand_shader.lineWidth" -> "Outline line width on the item.";
            case "hand_shader.glow" -> "Glow strength on the item.";
            case "hand_shader.brightness" -> "Item brightness adjustment.";
            case "hand_shader.fill" -> "Fill strength over the item surface.";
            case "hand_shader.materialStrength" -> "How strongly the shader reacts to the item's material.";
            case "hand_shader.textureDetail" -> "Amount of texture detail kept under the shader.";
            // Projectile effects - ProjectileEffectsModule read in 1.5.3
            case "projectile_effects.mode" -> "Effect style: ghost trails or sparks.";
            case "projectile_effects.scope" -> "Apply to all projectiles or only your own.";
            case "projectile_effects.pearls" -> "Show effects on thrown ender pearls.";
            case "projectile_effects.arrows" -> "Show effects on arrows.";
            case "projectile_effects.rockets" -> "Show effects on firework rockets.";
            case "projectile_effects.throwables" -> "Show effects on snowballs, eggs and similar throwables.";
            case "projectile_effects.windCharges" -> "Show effects on wind charges.";
            case "projectile_effects.particles" -> "Emit particles along the flight path.";
            case "projectile_effects.impacts" -> "Show an impact burst where projectiles land.";
            case "projectile_effects.size" -> "Effect size.";
            case "projectile_effects.trailLength" -> "How long the trail stays visible.";
            case "projectile_effects.intensity" -> "Overall effect strength.";
            // Spawner beam - parity SpawnerBeam read in 1.5.3
            case "spawner_beam.color" -> "Color of the beam above spawners.";
            case "spawner_beam.rainbow" -> "Rainbow colored beams.";
            case "spawner_beam.beamHeight" -> "Height of the beam in blocks.";
            case "spawner_beam.beamWidth" -> "Thickness of the beam in tenths of a block.";
            case "spawner_beam.pulse" -> "The beam slowly breathes.";
            case "spawner_beam.outline" -> "Draw a box around the spawner itself.";
            case "spawner_beam.throughWalls" -> "Show the beams through blocks.";
            case "spawner_beam.tracers" -> "Draw a line from your crosshair to every spawner.";
            case "spawner_beam.notify" -> "Notify when a new spawner is found.";
            case "spawner_beam.range" -> "Maximum distance in blocks to mark spawners.";
            // Weather - WeatherModule read in 1.5.3
            case "weather.mode" -> "Weather particle style.";
            case "weather.colors" -> "Particle colors follow your theme or a custom color.";
            case "weather.customColor" -> "Custom particle color when Colors is set to custom.";
            case "weather.density" -> "How many particles spawn.";
            case "weather.radius" -> "Radius in blocks around you that spawns particles.";
            case "weather.speed" -> "Particle fall speed.";
            case "weather.size" -> "Particle size.";
            case "weather.wind" -> "Wind push on the particles.";
            case "weather.brightness" -> "Particle brightness.";
            case "weather.glow" -> "Glow strength on the particles.";
            case "weather.nearFade" -> "Fade particles out this close to the camera.";
            case "weather.surfaceFade" -> "Fade particles as they near the ground surface.";
            // Animations - AnimationsModule read in 1.5.3
            case "animations.style" -> "First-person swing and equip animation style.";
            case "animations.hands" -> "Which hands the animation applies to.";
            case "animations.swingSpeed" -> "Swing animation speed.";
            case "animations.swingSize" -> "Swing animation size.";
            case "animations.smoothSwitch" -> "Animate items moving in and out when you switch slots.";
            case "animations.switchDepth" -> "How far down items move on switch.";
            case "animations.motion" -> "Camera motion effects.";
            case "animations.cameraSway" -> "Camera sway while moving.";
            case "animations.walkSway" -> "View bobbing while walking.";
            case "animations.landing" -> "Camera dip on landing.";
            case "animations.idleMotion" -> "Subtle idle motion of the view.";
            case "animations.viewmodel" -> "Enable the advanced viewmodel adjustments.";
            // Name tags - NameTagsModule implementation read in 1.5.3
            case "name_tags.scale" -> "Nametag text size.";
            case "name_tags.fadeDistance" -> "Hide nametags beyond this distance in blocks.";
            case "name_tags.verticalOffset" -> "Vertical offset from the default nametag position.";
            case "name_tags.limit" -> "Maximum number of nametags drawn at once.";
            case "name_tags.hideVanillaNameTags" -> "Hide the vanilla nametag so only this one shows.";
            case "name_tags.distance" -> "Append the distance in meters to the name.";
            case "name_tags.healthNumber" -> "Append the player's health in HP to the name.";
            case "name_tags.totemPops" -> "Append how many totems the player has popped.";
            case "name_tags.hands" -> "Show the items the player is holding.";
            case "name_tags.armor" -> "Show the player's armor pieces.";
            case "name_tags.enchantments" -> "Show the enchantments on held and worn items.";
            case "name_tags.showInvisible" -> "Show nametags for invisible players.";
            case "name_tags.scaleWithDistance" -> "Grow the nametag with distance so far players stay readable.";
            case "name_tags.showBedStatus" -> "Show each player's BedWars bed status from the sidebar.";
            case "name_tags.showTeamCount" -> "Show each BedWars team's player count from the sidebar.";
            // Xray - implementation read in 1.5.3
            case "xray.exposedOnly" -> "Show only ores with at least one face touching non-solid blocks; buried ores stay hidden.";
            case "xray.opacity" -> "Terrain opacity in percent for non-ore blocks while xray is active.";
            case "xray.ancientDebris" -> "Include ancient debris in the highlight list.";
            case "xray.ancientDebrisColor" -> "Color for ancient debris highlights.";
            case "xray.coalOre" -> "Include coal ore in the highlight list.";
            case "xray.coalOreColor" -> "Color for coal ore highlights.";
            case "xray.copperOre" -> "Include copper ore in the highlight list.";
            case "xray.copperOreColor" -> "Color for copper ore highlights.";
            case "xray.deepslateCoalOre" -> "Include deepslate coal ore in the highlight list.";
            case "xray.deepslateCoalOreColor" -> "Color for deepslate coal ore highlights.";
            case "xray.deepslateCopperOre" -> "Include deepslate copper ore in the highlight list.";
            case "xray.deepslateCopperOreColor" -> "Color for deepslate copper ore highlights.";
            case "xray.deepslateDiamondOre" -> "Include deepslate diamond ore in the highlight list.";
            case "xray.deepslateDiamondOreColor" -> "Color for deepslate diamond ore highlights.";
            case "xray.deepslateEmeraldOre" -> "Include deepslate emerald ore in the highlight list.";
            case "xray.deepslateEmeraldOreColor" -> "Color for deepslate emerald ore highlights.";
            case "xray.deepslateGoldOre" -> "Include deepslate gold ore in the highlight list.";
            case "xray.deepslateGoldOreColor" -> "Color for deepslate gold ore highlights.";
            case "xray.deepslateIronOre" -> "Include deepslate iron ore in the highlight list.";
            case "xray.deepslateIronOreColor" -> "Color for deepslate iron ore highlights.";
            case "xray.deepslateLapisOre" -> "Include deepslate lapis ore in the highlight list.";
            case "xray.deepslateLapisOreColor" -> "Color for deepslate lapis ore highlights.";
            case "xray.deepslateRedstoneOre" -> "Include deepslate redstone ore in the highlight list.";
            case "xray.deepslateRedstoneOreColor" -> "Color for deepslate redstone ore highlights.";
            case "xray.diamondOre" -> "Include diamond ore in the highlight list.";
            case "xray.diamondOreColor" -> "Color for diamond ore highlights.";
            case "xray.emeraldOre" -> "Include emerald ore in the highlight list.";
            case "xray.emeraldOreColor" -> "Color for emerald ore highlights.";
            case "xray.goldOre" -> "Include gold ore in the highlight list.";
            case "xray.goldOreColor" -> "Color for gold ore highlights.";
            case "xray.ironOre" -> "Include iron ore in the highlight list.";
            case "xray.ironOreColor" -> "Color for iron ore highlights.";
            case "xray.lapisOre" -> "Include lapis ore in the highlight list.";
            case "xray.lapisOreColor" -> "Color for lapis ore highlights.";
            case "xray.netherGoldOre" -> "Include nether gold ore in the highlight list.";
            case "xray.netherGoldOreColor" -> "Color for nether gold ore highlights.";
            case "xray.netherQuartzOre" -> "Include nether quartz ore in the highlight list.";
            case "xray.netherQuartzOreColor" -> "Color for nether quartz ore highlights.";
            case "xray.redstoneOre" -> "Include redstone ore in the highlight list.";
            case "xray.redstoneOreColor" -> "Color for redstone ore highlights.";
            // Storage ESP - implementation read in 1.5.3
            case "storage_finder.color" -> "Shared color for storage highlights when per-type colors are off.";
            case "storage_finder.markOpened" -> "Tint storage you have already opened this session.";
            // Block entity finder - BaseFinderModule group config read in 1.5.3
            case "block_entity_finder.range" -> "Search radius in blocks around you.";
            case "block_entity_finder.color" -> "Shared highlight color; the per-group colors below are used instead.";
            case "block_entity_finder.throughWalls" -> "Highlights are always drawn through terrain for this module.";
            case "block_entity_finder.shape" -> "Highlight style: outline lines only, side faces only, or both.";
            case "block_entity_finder.tracers" -> "Draw tracer lines from you to highlighted block entities.";
            case "block_entity_finder.storage" -> "Include storage blocks such as chests and barrels.";
            case "block_entity_finder.storageColor" -> "Color for storage block highlights.";
            case "block_entity_finder.storageColorAlpha" -> "Fill opacity for storage block highlights.";
            case "block_entity_finder.utility" -> "Include hoppers, droppers, dispensers and crafters.";
            case "block_entity_finder.utilityColor" -> "Color for utility block highlights.";
            case "block_entity_finder.utilityColorAlpha" -> "Fill opacity for utility block highlights.";
            case "block_entity_finder.furnaces" -> "Include furnaces, blast furnaces and smokers.";
            case "block_entity_finder.furnacesColor" -> "Color for furnace highlights.";
            case "block_entity_finder.furnacesColorAlpha" -> "Fill opacity for furnace highlights.";
            case "block_entity_finder.signs" -> "Include signs and hanging signs.";
            case "block_entity_finder.signsColor" -> "Color for sign highlights.";
            case "block_entity_finder.signsColorAlpha" -> "Fill opacity for sign highlights.";
            case "block_entity_finder.beds" -> "Include beds.";
            case "block_entity_finder.bedsColor" -> "Color for bed highlights.";
            case "block_entity_finder.bedsColorAlpha" -> "Fill opacity for bed highlights.";
            case "block_entity_finder.banners" -> "Include banners.";
            case "block_entity_finder.bannersColor" -> "Color for banner highlights.";
            case "block_entity_finder.bannersColorAlpha" -> "Fill opacity for banner highlights.";
            case "block_entity_finder.heads" -> "Include skull blocks and heads.";
            case "block_entity_finder.headsColor" -> "Color for head highlights.";
            case "block_entity_finder.headsColorAlpha" -> "Fill opacity for head highlights.";
            case "block_entity_finder.workshop" -> "Include brewing stands, enchanting tables, beacons, jukeboxes and similar functional blocks.";
            case "block_entity_finder.workshopColor" -> "Color for workshop block highlights.";
            case "block_entity_finder.workshopColorAlpha" -> "Fill opacity for workshop block highlights.";
            case "block_entity_finder.natural" -> "Include spawners, vaults, portals, sculk blocks and bells.";
            case "block_entity_finder.naturalColor" -> "Color for natural block highlights.";
            case "block_entity_finder.naturalColorAlpha" -> "Fill opacity for natural block highlights.";
            case "storage_finder.barrel" -> "Highlight barrels.";
            case "storage_finder.barrelColor" -> "Color for barrel highlights.";
            case "storage_finder.chest" -> "Highlight chests.";
            case "storage_finder.chestColor" -> "Color for chest highlights.";
            case "storage_finder.enderChest" -> "Highlight ender chests.";
            case "storage_finder.enderChestColor" -> "Color for ender chest highlights.";
            case "storage_finder.furnace" -> "Highlight furnaces.";
            case "storage_finder.furnaceColor" -> "Color for furnace highlights.";
            case "storage_finder.hideOpened" -> "Hide storage you have already opened this session.";
            case "storage_finder.highlightAlpha" -> "Fill opacity in percent for the highlight boxes.";
            case "storage_finder.hopper" -> "Highlight hoppers.";
            case "storage_finder.hopperColor" -> "Color for hopper highlights.";
            case "storage_finder.maxYLevel" -> "Only highlight storage at or below this Y level.";
            case "storage_finder.mode" -> "Highlight style: box, wireframe, glow, shader or 2D.";
            case "storage_finder.openedColor" -> "Color used for storage you have already opened.";
            case "storage_finder.perTypeColors" -> "Use the per-storage-type colors instead of the shared color.";
            case "storage_finder.range" -> "Search radius in chunks around you.";
            case "storage_finder.shulkerBox" -> "Highlight shulker boxes.";
            case "storage_finder.shulkerBoxColor" -> "Color for shulker box highlights.";
            case "storage_finder.spawner" -> "Highlight spawners.";
            case "storage_finder.spawnerColor" -> "Color for spawner highlights.";
            case "storage_finder.throughWalls" -> "Draw highlights through terrain.";
            case "storage_finder.tracers" -> "Draw tracer lines to highlighted storage.";
            case "storage_finder.trappedChest" -> "Highlight trapped chests.";
            case "storage_finder.trappedChestColor" -> "Color for trapped chest highlights.";
            default -> null;
        };
        if (own != null) return own;
        String legacy = LegacyBridge.settingDescription(id, key);
        if (legacy != null && !legacy.isBlank()) return legacy;
        if (id.equals("freecam")) return FreecamModule.settingDescription(key);
        return null;
    }
}
