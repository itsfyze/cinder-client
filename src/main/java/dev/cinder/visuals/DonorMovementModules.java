package dev.cinder.visuals;


/** Adapted from SoberClient Free/Violet, GPL-3.0-or-later.
 * FlySpeed.java, NoJumpDelay.java, EntitySpeed.java, EntityControlVehicleHook.java,
 * and VanillaSpeedMode.java. Authority is enforced by LocalMovementParityRuntime.
 */
public final class DonorMovementModules {
    private DonorMovementModules() {}

    public static final class FlySpeed extends VisualModule {
        public boolean elytraBoost = true;
        public int elytraSpeed = 45;
        public int acceleration = 6;
        public boolean holdForward = true;
        public boolean creativeFlight = true;
        public int creativeSpeed = 250;
        @Override public String id() { return "fly_speed"; }




    }

    public static final class NoJumpDelay extends VisualModule {
        public int cooldown = 0;
        public int variance = 0;
        @Override public String id() { return "no_jump_delay"; }


    }

    public static final class EntitySpeed extends VisualModule {
        public float horizontalSpeed = 10.0F;
        public boolean onlyOnGround = false;
        public boolean inWater = true;
        @Override public String id() { return "entity_speed"; }


    }

    public static String description(String id, String key) {
        return switch (id + "." + key) {
            case "fly_speed.elytraBoost" -> "Pushes you forward while gliding with an elytra.";
            case "fly_speed.elytraSpeed" -> "Top gliding speed in blocks per second.";
            case "fly_speed.acceleration" -> "How fast you reach the top speed.";
            case "fly_speed.holdForward" -> "Only boosts while you hold the forward key.";
            case "fly_speed.creativeFlight" -> "Faster flight when the integrated server grants flight.";
            case "fly_speed.creativeSpeed" -> "Creative flying speed in percent of vanilla.";
            case "no_jump_delay.cooldown" -> "Jump rearm cooldown in ticks; multiplayer server physics still apply.";
            case "no_jump_delay.variance" -> "Additional random cooldown ticks.";
            case "entity_speed.horizontalSpeed" -> "Horizontal riding speed in blocks per second.";
            case "entity_speed.onlyOnGround" -> "Only modify riding speed on ground or rails.";
            case "entity_speed.inWater" -> "Allow riding speed changes in water.";
            case "speed.mode" -> "Donor Vanilla or Strafe client movement, or private-world legacy attribute scaling.";
            case "speed.strafeSpeed" -> "Original strafe acceleration multiplier.";
            case "speed.vanillaSpeed" -> "Horizontal movement speed in blocks per second.";
            case "speed.inLiquids" -> "Allow the Vanilla mode in water or lava.";
            case "speed.whenSneaking" -> "Allow the Vanilla mode while sneaking.";
            case "speed.onlyOnGround" -> "Only apply Vanilla mode on the ground.";
            case "fly.mode" -> "Abilities grants flight only in private worlds; online it scales existing server-granted flight. Legacy scales granted flight.";
            case "fly.flySpeed" -> "Speed for Abilities and Velocity. Only a private host can grant flight.";
            case "fast_break.mode" -> "Damage uses the authoritative mining-speed attribute; Haste uses a server-owned effect.";
            case "fast_break.speedPercent" -> "How much faster you mine in percent. 100 is normal speed.";
            case "fast_break.haste" -> "Level of the Haste effect.";
            case "fast_break.noBreakDelay" -> "Remove the client pause before mining the next block; the server still validates breaking.";
            case "boat_no_clip.speed", "boat_no_clip.speedInsideBlocks", "boat_no_clip.verticalSpeed", "boat_no_clip.fallSpeed" -> "Jump to rise, sprint to descend and sneak to dismount. Vehicle up/down bindings override these defaults. Phasing requires a private world.";
            case "vehicle_fly.phase" -> "Phase requires private-world authority. Multiplayer keeps native collisions.";
            case "vehicle_fly.speed", "vehicle_fly.verticalSpeed" -> "Original vehicle motion; remote servers retain movement validation.";
            case "elytra_fly.autoTakeOff", "elytra_fly.elytraReplace", "elytra_fly.chestSwap", "elytra_fly.replenishFireworks", "elytra_fly.useFireworks" -> "Server-owned automation in private worlds; remote use requires normal vanilla gliding and inventory.";
            case "trident_boost.dryRiptide" -> "Allow dry Riptide when not in water or rain. Remote vanilla servers may still reject the use.";
            case "reach.mode" -> "Legacy server-granted cap or donor extra range in private worlds.";
            case "reach.entityExtra" -> "Extra entity interaction range in tenths of a block.";
            case "reach.blockExtra" -> "Extra block interaction range in tenths of a block.";
            default -> null;
        };
    }
}
