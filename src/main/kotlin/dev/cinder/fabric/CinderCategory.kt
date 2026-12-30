package dev.cinder.fabric

enum class CinderCategory(val title: String, val parent: CinderCategory? = null) {
    CINDER("Cinder"),
    PLAYER("Player", CINDER),
    COMBAT("Combat", CINDER),
    RENDER("Render", CINDER),
    VISUALS("Visuals", CINDER),
    BLATANT("AC Off", CINDER),
    WORLD("World", CINDER),
    CLIENT("Client", CINDER),
    OTHER("Other", CINDER),
    MOVEMENT("Movement", CINDER),
    HOTKEY("Hotkey", CINDER),
    MINIGAMES("Minigames", CINDER),
    CONFIG("Config", CLIENT),
    SUMO("Sumo", MINIGAMES),
    BASE_FINDER("Base Finding", CINDER);

    internal val panelKey get() = when (this) {
        BLATANT -> "Blatant"
        BASE_FINDER -> "BaseFinder"
        else -> title
    }

    companion object {
        internal val baseFindingOrder = listOf(
            "sus_chunks", "activity_chunks", "chunk_finder", "chunk_scanner", "suspicious_esp", "tunnel_hole_esp",
            "bedrock_void_esp", "light_finder", "seed_chunk_finder", "spawner_beam", "freelook", "block_esp",
            "storage_finder", "block_notifier", "tracers", "light_debug", "render_distance_toggle", "block_entity_finder",
            "motion_scanner", "activity_inspector", "block_discovery", "block_survey", "light_survey", "shaft_survey",
            "cave_analyzer", "cave_sus"
        )

        internal fun forVisualModule(id: String) = when (id) {
            "item_esp", "name_tags", "target_renderer", "breadcrumbs", "target_hud", "armor_status", "item_alert", "block_counter", "tnt_timer", "xray",
            "skin_changer", "other_player_skin_changer", "name_changer", "other_player_name_changer" -> RENDER
            "fly", "reach", "trident_boost", "speed", "high_jump", "step", "fast_break", "no_fall", "fast_use", "spider", "jesus", "boat_no_clip", "vehicle_fly", "elytra_fly", "fly_speed", "entity_speed", "no_jump_delay" -> BLATANT
            "mace_hud", "trajectory_preview", "player_esp", "aspect" -> RENDER
            "sprint", "stop_motion", "inv_move", "no_slow", "keep_sprint" -> MOVEMENT
            "fall_speed", "auto_jump", "auto_tool", "fast_place", "safe_walk", "bridger", "auto_place" -> PLAYER
            "fake_chat", "spectator_detector", "freecam", "anti_vanish" -> OTHER
            "chat_logger" -> WORLD
            "coord_snapper", "fps_optimizer", "creamy_keys", "animated_typing" -> CLIENT
            "auto_weapon", "aim_assist", "left_clicker", "stap", "wtap" -> COMBAT
            "right_clicker" -> PLAYER
            "bedwars_team_hud" -> MINIGAMES
            else -> if (id in baseFindingOrder) BASE_FINDER else VISUALS
        }
    }
}


