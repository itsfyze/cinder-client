package dev.cinder.fabric.effects;

import dev.cinder.visuals.*;
import dev.cinder.acoff.SourceMovementBridge;
import dev.cinder.visuals.DonorMovementModules.*;
import dev.cinder.visuals.LocalAttributeModules.Speed;
import dev.cinder.visuals.LocalAttributeModules.FastBreak;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;
import java.util.UUID;

/** Client prediction and private-world authority adapter for supported donor mechanics.
 * Native remote packets, permission flags and server validation are not overridden.
 */
public final class LocalMovementParityRuntime {
    private static final Identifier ENTITY_RANGE = Identifier.of("cinder", "donor_entity_range");
    private static final Identifier BLOCK_RANGE = Identifier.of("cinder", "donor_block_range");
    private static volatile Session session;
    private static FlightGrant grant;
    private static ServerPlayerEntity hasteOwner;
    private static StatusEffectInstance ownedHaste;
    private static ServerPlayerEntity rangeOwner;
    private static ClientPlayerEntity clientRangeOwner;


    private LocalMovementParityRuntime() {}

    public static void register(VisualRegistry registry) {
        var fly = (FlyModule) registry.get("fly");
        var flight = (FlySpeed) registry.get("fly_speed");
        var entitySpeed = (EntitySpeed) registry.get("entity_speed");
        var jump = (NoJumpDelay) registry.get("no_jump_delay");
        var speed = (Speed) registry.get("speed");
        var reach = (ReachModule) registry.get("reach");
        var fastBreak = (FastBreak) registry.get("fast_break");
        var fastUse = (FastUseModule) registry.get("fast_use");
        var elytra = registry.get("elytra_fly");
        var boat = registry.get("boat_no_clip");
        var vehicle = (dev.cinder.visuals.VehicleFlyModule) registry.get("vehicle_fly");
        var trident = (TridentBoostModule) registry.get("trident_boost");

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            var server = client.getServer();
            var player = client.player;
            if (player == null || client.world == null || !player.isAlive()
                    || client.getOverlay() != null || !client.isWindowFocused()) {
                session = null;
                clearClientRange();
                SourceMovementBridge.side().disableSpeed();
                return;
            }
            // A null authority denotes a normal multiplayer client session, never a server grant.
            var authority = server != null && !server.isRemote() ? server : null;
            var ridden = player.getVehicle();
            boolean ridingBoat = ridden instanceof net.minecraft.entity.vehicle.AbstractBoatEntity;
            boolean vehicleOverride = ridingBoat && boat.enabled()
                    || vehicle.enabled() && (ridingBoat || vehicle.allVehicles);
            session = new Session(authority,player,client.world,player.getUuid(),
                    fly.enabled() && fly.mode == FlyModule.Mode.Abilities, fly.flySpeed,
                    flight.enabled() && flight.creativeFlight && !fly.enabled(), flight.creativeSpeed,
                    flight.enabled() && flight.elytraBoost && !elytra.enabled(), flight.elytraSpeed, flight.acceleration, flight.holdForward,
                    jump.enabled(),jump.cooldown,jump.variance,
                    speed.enabled() ? speed.mode : Speed.Mode.LegacyAttribute,speed.vanillaSpeed,speed.strafeSpeed,speed.inLiquids,speed.whenSneaking,speed.onlyOnGround,
                    entitySpeed.enabled() && !vehicleOverride,entitySpeed.horizontalSpeed,entitySpeed.onlyOnGround,entitySpeed.inWater,
                    reach.enabled() && reach.mode == ReachModule.Mode.Extra,reach.entityExtra,reach.blockExtra,
                    fastBreak.enabled() && fastBreak.mode == FastBreak.Mode.Haste,fastBreak.haste,
                    fastBreak.enabled(),fastBreak.mode,fastBreak.speedPercent,fastBreak.haste,
                    fastBreak.enabled() && fastBreak.noBreakDelay,fastUse.enabled(),fastUse.mode,
                    trident.enabled() && trident.dryRiptide, trident.enabled() ? trident.boost : 1);
            updateClientRange(player, session);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            var player = client.player;
            if (player != null) {
                tickSpeed(player);
                boostElytra(player);
                tickFlyClient(player, fly);
            } else SourceMovementBridge.side().disableSpeed();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client) -> {session = null; clearClientRange(); SourceMovementBridge.clearSide();});
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!(server instanceof IntegratedServer integrated)) return;
            var profile = integrated.getHostProfile();
            var host = profile == null ? null : integrated.getPlayerManager().getPlayer(profile.id());
            var s = host == null ? null : rules(host);
            if (s == null || s.server() != integrated) {
                SourceMovementBridge.side().disableSpeed();
                if (grant != null && grant.server == integrated) releaseGrant();
                if (hasteOwner != null && hasteOwner.getEntityWorld().getServer() == integrated) releaseHaste();
                if (rangeOwner != null && rangeOwner.getEntityWorld().getServer() == integrated) releaseRange();
                return;
            }
            tickSpeed(host);
            updateGrant(host,s);
            updateHaste(host,s);
            updateRange(host,s);
            boostElytra(host);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (server instanceof IntegratedServer) SourceMovementBridge.clearSide();
            if (grant != null && grant.server == server) releaseGrant();
            if (hasteOwner != null && hasteOwner.getEntityWorld().getServer() == server) releaseHaste();
            if (rangeOwner != null && rangeOwner.getEntityWorld().getServer() == server) releaseRange();
        });
    }

    private static Session rules(PlayerEntity player) {
        var s = session;
        if (s == null || !player.isAlive()) return null;
        if (player instanceof ServerPlayerEntity host) {
            return s.server() != null && !s.server().isRemote() && s.server().isOnThread() && host.getEntityWorld().getServer() == s.server()
                && s.server().isHost(host.getPlayerConfigEntry()) && s.id().equals(host.getUuid())
                && s.world().getRegistryKey() == host.getEntityWorld().getRegistryKey() ? s : null;
        }
        return player == s.player() && player.getEntityWorld() == s.world()
                && MinecraftClient.getInstance().isOnThread() ? s : null;
    }

    private static void tickFlyClient(ClientPlayerEntity player, FlyModule fly) {
        if (!fly.enabled() || fly.mode != FlyModule.Mode.Velocity || rules(player) == null
                || player.isSpectator() || player.hasVehicle() || player.isOnGround()
                || player.getAbilities().flying || player.isGliding()) return;
        var options = MinecraftClient.getInstance().options;
        double speed = fly.flySpeed * 5.0;
        double vertical = (options.jumpKey.isPressed() ? speed : 0) - (options.sneakKey.isPressed() ? speed : 0);
        var direction = SourceMovementBridge.horizontal(player, input(player), speed * 20);
        player.setVelocity(direction.x, vertical, direction.z);
        if (fly.velocityNoSneak) player.setSneaking(false);
    }

    public static double riptideBoost(PlayerEntity player) {
        var active = rules(player);
        return active == null || active.riptideBoost() == 1 || player.isSpectator()
                ? 1 : SourceMovementBridge.side().trident(active.riptideBoost());
    }

    /** Allow dry riptide when the local Cinder session has it enabled.
     * On remote servers this only affects the client-side check; vanilla servers still validate riptide.
     */
    public static boolean dryRiptide(PlayerEntity player) {
        var s = rules(player);
        return s != null && !player.isSpectator() && s.dryRiptide()
                && SourceMovementBridge.side().dryRiptide(true);
    }

    private static PlayerInput input(PlayerEntity player) {
        return player instanceof ServerPlayerEntity host ? host.getPlayerInput()
                : ((ClientPlayerEntity) player).input.playerInput;
    }

    private static void configureSpeed(PlayerEntity player,Session s) {
        SourceMovementBridge.side().configureSpeed(player,s.speedMode().name(),s.speedBps(),
                s.strafeMultiplier(),s.inLiquids(),s.whenSneaking(),s.onlyOnGround());
    }

    private static void tickSpeed(PlayerEntity player) {
        var s = rules(player);
        if (s != null && s.speedMode() != Speed.Mode.LegacyAttribute && !player.isSpectator()
                && !player.getAbilities().flying && !player.isGliding() && !player.hasVehicle()) {
            configureSpeed(player,s);
            SourceMovementBridge.side().tickSpeed(player);
        } else SourceMovementBridge.side().disableSpeed();
    }

    public static Vec3d move(Entity entity, MovementType type, Vec3d movement) {
        if (type != MovementType.SELF) return movement;
        var vehicleMotion = LocalVehicleRuntime.clientMovement(entity,movement);
        if (vehicleMotion != movement) return vehicleMotion;
        Vec3d result = movement;
        if (entity instanceof PlayerEntity player) {
            var s = rules(player);
            if (s == null || s.speedMode() == Speed.Mode.LegacyAttribute || player.isSpectator() || player.getAbilities().flying
                || player.isGliding() || player.isClimbing() || player.hasVehicle()
                || !s.whenSneaking() && player.isSneaking()
                || s.speedMode() == Speed.Mode.Vanilla && s.onlyOnGround() && !player.isOnGround()
                || !s.inLiquids() && (player.isTouchingWater() || player.isInLava())) return movement;
            configureSpeed(player,s);
            return SourceMovementBridge.side().speedMove(player,input(player),movement);
        } else if (entity.getControllingPassenger() instanceof PlayerEntity rider && rider.getVehicle() == entity) {
            var s = rules(rider);
            if (s != null && s.server() == null && !entity.isLogicalSideForUpdatingMovement()) return movement;
            if (s == null || !s.entitySpeed() || rider.isSpectator() || entity.hasVehicle()
                ) return movement;
            result = SourceMovementBridge.side().ride(rider,input(rider),entity,movement,s.rideBps(),s.rideOnlyGround(),s.rideInWater());
        }
        if (result != movement && movement == entity.getVelocity()) entity.setVelocity(result);
        return result;
    }

    public static int rearm(LivingEntity entity, int old, int vanilla) {
        if (vanilla <= old || !(entity instanceof PlayerEntity player) || player.isSpectator()) return vanilla;
        var s = rules(player);
        if (s == null || !s.noJumpDelay()) return vanilla;
        return SourceMovementBridge.side().rearm(vanilla,s.jumpCooldown(),s.jumpVariance());
    }

    public static int useCooldown(MinecraftClient client,int original) {
        if (original <= 0 || client.player == null) return original;
        var s = rules(client.player);
        if (s == null || !s.fastUse() || client.player.isSpectator()) return original;
        return SourceMovementBridge.side().fastUse(client.player,original,s.useMode().name());
    }

    public static int miningCooldown(MinecraftClient client,int original) {
        if (original <= 0 || client.player == null) return original;
        var s = rules(client.player);
        if (s == null || !s.fastBreak() || !s.noBreakDelay() || client.player.isSpectator()) return original;
        return SourceMovementBridge.side().mine(s.mineMode().name(),s.mineSpeed(),s.mineHaste(),s.noBreakDelay()).cooldown(original);
    }

    /** Adjust movement only when a remote server has already granted flight. */
    public static float grantedFlightSpeed(ClientPlayerEntity player,float original) {
        var s=rules(player);
        if(s==null || s.server()!=null || player.isSpectator() || player.hasVehicle()
                || !player.getAbilities().allowFlying || !player.getAbilities().flying) return original;
        float vanilla=player.getAbilities().getFlySpeed();
        if(vanilla<=0) return original;
        float desired=s.fly()?s.flySpeed():s.creativeBoost()?SourceMovementBridge.side().creativeSpeed(s.creativeSpeed()):vanilla;
        return original * desired / vanilla;
    }

    private static void boostElytra(PlayerEntity player) {
        var s = rules(player);
        if (s == null || !s.elytraBoost() || player.isSpectator() || !player.isGliding()
            || s.holdForward() && !input(player).forward()) return;
        SourceMovementBridge.side().boostElytra(player,input(player).forward(),s.elytraSpeed(),s.acceleration(),s.holdForward());
    }

    private static void updateGrant(ServerPlayerEntity host,Session s) {
        var abilities = host.getAbilities();
        boolean flight = s.fly() && !host.isSpectator() && !host.hasVehicle();
        boolean boost = s.creativeBoost() && abilities.allowFlying && abilities.flying && !host.hasVehicle();
        if (grant != null && (grant.owner != host || grant.flight != flight || grant.creative != host.isCreative()
                || grant.spectator != host.isSpectator() || !(flight || boost))) releaseGrant();
        if (!(flight || boost)) return;
        if (grant == null) grant = new FlightGrant(s.server(),host,flight);
        boolean changed = false;
        float speed = flight ? s.flySpeed() : SourceMovementBridge.side().creativeSpeed(s.creativeSpeed());
        if (flight) {
            boolean beforeAllow=abilities.allowFlying,beforeFlight=abilities.flying;
            float beforeSpeed=abilities.getFlySpeed();
            SourceMovementBridge.side().grantFlight(host,speed);
            if (!beforeAllow && abilities.allowFlying) grant.grantedAllow=true;
            if (!beforeFlight && abilities.flying) grant.grantedFlying=true;
            if (beforeSpeed != abilities.getFlySpeed()) { grant.lastSpeed=abilities.getFlySpeed();grant.changedSpeed=true; }
            changed=beforeAllow!=abilities.allowFlying || beforeFlight!=abilities.flying || beforeSpeed!=abilities.getFlySpeed();
        } else if (abilities.getFlySpeed() != speed) {
            abilities.setFlySpeed(speed);
            grant.lastSpeed = speed;
            grant.changedSpeed = true;
            changed = true;
        }
        if (changed) host.sendAbilitiesUpdate();
    }

    private static void releaseGrant() {
        var g = grant;
        grant = null;
        if (g == null || g.owner.isRemoved()) return;
        var a = g.owner.getAbilities();
        boolean restoreSpeed = g.changedSpeed && a.getFlySpeed() == g.lastSpeed;
        if (restoreSpeed) a.setFlySpeed(g.originalSpeed);
        if (g.creative == g.owner.isCreative() && g.spectator == g.owner.isSpectator()) {
            if (g.grantedAllow) a.allowFlying = g.allow;
            if (g.grantedFlying) a.flying = g.flying;
            g.owner.sendAbilitiesUpdate();
        } else if (restoreSpeed) g.owner.sendAbilitiesUpdate();
    }

    private static void updateHaste(ServerPlayerEntity host,Session s) {
        if (hasteOwner != null && (hasteOwner != host || !s.haste() || host.isSpectator())) releaseHaste();
        if (!s.haste() || host.isSpectator()) return;
        int level = SourceMovementBridge.side().mine("Haste",s.mineSpeed(),s.hasteLevel(),s.noBreakDelay()).hasteLevel();
        var current = host.getStatusEffect(StatusEffects.HASTE);
        if (current != null && current != ownedHaste) return;
        if (current == ownedHaste && current != null && current.getAmplifier() != level-1) {
            releaseHaste();
            current = host.getStatusEffect(StatusEffects.HASTE);
        }
        if (current == null || current.getDuration() < 40) {
            host.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE,200,level-1,false,false,false));
            ownedHaste = host.getStatusEffect(StatusEffects.HASTE);
            hasteOwner = host;
        }
    }

    private static void releaseHaste() {
        if (hasteOwner != null && ownedHaste != null && hasteOwner.getStatusEffect(StatusEffects.HASTE) == ownedHaste
                && !ownedHaste.isInfinite() && ownedHaste.getDuration() <= 200
                && !ownedHaste.isAmbient() && !ownedHaste.shouldShowParticles() && !ownedHaste.shouldShowIcon())
            hasteOwner.removeStatusEffect(StatusEffects.HASTE);
        hasteOwner = null;
        ownedHaste = null;
    }

    private static void updateRange(ServerPlayerEntity host,Session s) {
        if (rangeOwner != null && rangeOwner != host) releaseRange();
        if (!s.extraRange() || host.isSpectator()) { if (rangeOwner == host) releaseRange(); return; }
        rangeOwner = host;
        SourceMovementBridge.side().configureReach(s.entityExtra(), s.blockExtra());
        range(host,EntityAttributes.ENTITY_INTERACTION_RANGE,ENTITY_RANGE,SourceMovementBridge.side().entityExtra());
        range(host,EntityAttributes.BLOCK_INTERACTION_RANGE,BLOCK_RANGE,SourceMovementBridge.side().blockExtra());
    }

    private static void releaseRange() {
        if (rangeOwner == null) return;
        range(rangeOwner,EntityAttributes.ENTITY_INTERACTION_RANGE,ENTITY_RANGE,0);
        range(rangeOwner,EntityAttributes.BLOCK_INTERACTION_RANGE,BLOCK_RANGE,0);
        rangeOwner = null;
    }

    private static void updateClientRange(ClientPlayerEntity player, Session s) {
        if (clientRangeOwner != null && clientRangeOwner != player) clearClientRange();
        if (!s.extraRange() || player.isSpectator()) { clearClientRange(); return; }
        clientRangeOwner = player;
        SourceMovementBridge.side().configureReach(s.entityExtra(), s.blockExtra());
        clientRange(player,EntityAttributes.ENTITY_INTERACTION_RANGE,ENTITY_RANGE,SourceMovementBridge.side().entityExtra());
        clientRange(player,EntityAttributes.BLOCK_INTERACTION_RANGE,BLOCK_RANGE,SourceMovementBridge.side().blockExtra());
    }

    private static void clearClientRange() {
        var player = clientRangeOwner;
        if (player == null) return;
        clientRange(player,EntityAttributes.ENTITY_INTERACTION_RANGE,ENTITY_RANGE,0);
        clientRange(player,EntityAttributes.BLOCK_INTERACTION_RANGE,BLOCK_RANGE,0);
        clientRangeOwner = null;
    }

    private static void clientRange(ClientPlayerEntity player,net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> key,Identifier id,double extra) {
        var attribute = player.getAttributeInstance(key);
        if (attribute == null) return;
        var current = attribute.getModifier(id);
        if (current != null && (extra == 0 || current.value() != extra)) attribute.removeModifier(id);
        if (extra != 0 && !attribute.hasModifier(id))
            attribute.addTemporaryModifier(new EntityAttributeModifier(id,extra,EntityAttributeModifier.Operation.ADD_VALUE));
    }

    private static void range(ServerPlayerEntity host,net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> key,Identifier id,double extra) {
        var attribute = host.getAttributeInstance(key);
        if (attribute == null) return;
        var current = attribute.getModifier(id);
        if (current != null && (extra == 0 || current.value() != extra)) attribute.removeModifier(id);
        if (extra != 0 && !attribute.hasModifier(id))
            attribute.addTemporaryModifier(new EntityAttributeModifier(id,extra,EntityAttributeModifier.Operation.ADD_VALUE));
    }

    private static final class FlightGrant {
        final IntegratedServer server;
        final ServerPlayerEntity owner;
        final boolean flight,allow,flying,creative,spectator;
        final float originalSpeed;
        boolean grantedAllow,grantedFlying,changedSpeed;
        float lastSpeed;
        FlightGrant(IntegratedServer server,ServerPlayerEntity owner,boolean flight) {
            this.server=server;this.owner=owner;this.flight=flight;
            var abilities=owner.getAbilities();
            allow=abilities.allowFlying;flying=abilities.flying;originalSpeed=abilities.getFlySpeed();
            creative=owner.isCreative();spectator=owner.isSpectator();
        }
    }

    private record Session(IntegratedServer server,ClientPlayerEntity player,ClientWorld world,UUID id,
        boolean fly,float flySpeed,boolean creativeBoost,int creativeSpeed,
        boolean elytraBoost,int elytraSpeed,int acceleration,boolean holdForward,
        boolean noJumpDelay,int jumpCooldown,int jumpVariance,
        Speed.Mode speedMode,float speedBps,float strafeMultiplier,boolean inLiquids,boolean whenSneaking,boolean onlyOnGround,
        boolean entitySpeed,float rideBps,boolean rideOnlyGround,boolean rideInWater,
        boolean extraRange,int entityExtra,int blockExtra,boolean haste,int hasteLevel,
        boolean fastBreak,FastBreak.Mode mineMode,int mineSpeed,int mineHaste,boolean noBreakDelay,boolean fastUse,FastUseModule.Mode useMode,
        boolean dryRiptide,float riptideBoost) {}
}

