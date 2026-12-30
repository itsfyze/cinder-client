package dev.cinder.fabric.effects;

import dev.cinder.visuals.BoatNoClipModule;
import dev.cinder.visuals.VehicleFlyModule;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.PlayerInput;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import dev.cinder.acoff.SourceMovementBridge;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

public final class LocalVehicleRuntime {
    private static volatile Request request;
    private static Ride ride;

    private LocalVehicleRuntime() {}

    public static void register(BoatNoClipModule noclip, VehicleFlyModule fly, KeyBinding.Category category) {
        var forward = bind("forward", category);
        var back = bind("back", category);
        var left = bind("left", category);
        var right = bind("right", category);
        var height = bind("height", category);
        var up = bind("up", category);
        var down = bind("down", category);
        var exit = bind("exit", category);

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            var server = client.getServer();
            var player = client.player;
            var vehicle = player == null ? null : player.getVehicle();
            if ((!noclip.enabled() && !fly.enabled())
                    || vehicle == null || !player.isAlive() || player.isSpectator()
                    || vehicle.getControllingPassenger() != player || vehicle.hasVehicle()
                    || client.getOverlay() != null || !client.isWindowFocused()) {
                request = null;
                return;
            }
            if(server!=null && server.isRemote())server=null;
            boolean boatNoclip = noclip.enabled() && vehicle instanceof AbstractBoatEntity;
            if (!boatNoclip && (!fly.enabled() || !fly.allVehicles && !(vehicle instanceof AbstractBoatEntity))) {
                request = null;
                return;
            }

            var options = client.options;
            var movement = new PlayerInput(
                boatNoclip ? options.forwardKey.isPressed() : pressed(forward,options.forwardKey),
                boatNoclip ? options.backKey.isPressed() : pressed(back,options.backKey),
                boatNoclip ? options.leftKey.isPressed() : pressed(left,options.leftKey),
                boatNoclip ? options.rightKey.isPressed() : pressed(right,options.rightKey),
                boatNoclip ? pressed(up, options.jumpKey) : options.jumpKey.isPressed(),
                boatNoclip ? pressed(down, options.sprintKey) : options.sneakKey.isPressed(),
                options.sprintKey.isPressed());
            request = new Request(server, player.getEntityWorld().getRegistryKey(), player.getUuid(), vehicle.getUuid(),
                    movement,boatNoclip,noclip.speed,noclip.speedInsideBlocks,noclip.verticalSpeed,noclip.fallSpeed,
                    fly.speed,fly.verticalSpeed,fly.allVehicles,pressed(height,options.sprintKey),up.isPressed(),down.isPressed(),
                    server!=null && (boatNoclip || fly.phase),!boatNoclip && fly.faceLookDirection,
                    !boatNoclip && pressed(exit,options.jumpKey));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> request = null);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server instanceof IntegratedServer integrated) {
                if (!integrated.isRemote()) tick(integrated);
                else if (ride != null && ride.server == integrated) release();
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (ride != null && ride.server == server) release();
        });
    }

    private static KeyBinding bind(String key, KeyBinding.Category category) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.cinder.vehicle_fly." + key,
                GLFW.GLFW_KEY_UNKNOWN, category));
    }

    private static boolean pressed(KeyBinding binding, KeyBinding vanilla) {
        return (binding.isUnbound() ? vanilla : binding).isPressed();
    }

    private static int axis(boolean positive, boolean negative) {
        return (positive ? 1 : 0) - (negative ? 1 : 0);
    }

    public static boolean serverOwnsClientVehicle(Entity vehicle) {
        var active = request;
        if (active == null || active.server()==null || !active.vehicle().equals(vehicle.getUuid()) || !vehicle.getEntityWorld().isClient()) return false;
        var client = MinecraftClient.getInstance();
        return client.isOnThread() && client.getServer() == active.server() && !active.server().isRemote()
                && client.player != null && client.player.getVehicle() == vehicle
                && vehicle.getEntityWorld().getRegistryKey() == active.dimension();
    }

    private static void tick(IntegratedServer server) {
        var active = request;
        var host = active == null || active.server() != server ? null
                : server.getPlayerManager().getPlayer(active.rider());
        var vehicle = valid(host, active) ? host.getVehicle() : null;
        if (ride != null && ride.vehicle != vehicle) release();
        if (vehicle == null) return;
        if (active.exit()) {
            release();
            host.stopRiding();
            return;
        }
        if (ride == null) {
            if (active.phase() && !clear(vehicle)) return;
            ride = new Ride(server, vehicle, vehicle.getEntityPos());
        }
        if (!active.phase() && ride.phasing && !clear(vehicle)) vehicle.setPosition(ride.lastClear);
        ride.phasing = active.phase();

        var velocity = motion(host,vehicle,active);
        if (active.turn()) vehicle.setYaw(host.getYaw());

        var world = host.getEntityWorld();
        var bounds = vehicle.getBoundingBox().offset(velocity);
        if (!world.getWorldBorder().contains(bounds) || world.isOutOfHeightLimit(BlockPos.ofFloored(
                bounds.minX, bounds.minY, bounds.minZ)) || world.isOutOfHeightLimit(BlockPos.ofFloored(
                bounds.maxX, bounds.maxY, bounds.maxZ))) return;
        for (int x = ChunkSectionPos.getSectionCoord(MathHelper.floor(bounds.minX)); x <= ChunkSectionPos.getSectionCoord(MathHelper.floor(bounds.maxX)); x++) {
            for (int z = ChunkSectionPos.getSectionCoord(MathHelper.floor(bounds.minZ)); z <= ChunkSectionPos.getSectionCoord(MathHelper.floor(bounds.maxZ)); z++) {
                if (!world.getChunkManager().isChunkLoaded(x, z)) return;
            }
        }

        boolean originalNoClip = vehicle.noClip;
        try {
            vehicle.noClip = originalNoClip || active.phase();
            vehicle.setVelocity(velocity);
            vehicle.move(MovementType.SELF, velocity);
        } finally {
            vehicle.noClip = originalNoClip;
        }
        if (clear(vehicle)) ride.lastClear = vehicle.getEntityPos();
        if (host.getVehicle() == vehicle) vehicle.updatePassengerPosition(host);
    }

    private static Vec3d motion(PlayerEntity player,Entity vehicle,Request active) {
        var bridge=SourceMovementBridge.side();
        if(active.ghost() && vehicle instanceof AbstractBoatEntity boat)
            return bridge.boatMovement(boat,player,active.input(),active.boatSpeed(),active.insideSpeed(),active.boatVertical(),active.fallSpeed(),active.input().jump(),active.input().sneak());
        return bridge.vehicleMovement(player,active.input(),active.flySpeed(),active.flyVertical(),active.phase(),active.turn(),
                active.allVehicles(),active.height(),active.up(),active.down());
    }

    /** Only the native controlling client's SELF movement is adapted on remote worlds.
     * No noClip, teleports, ownership changes, custom movement packets or correction hooks.
     */
    public static Vec3d clientMovement(Entity vehicle,Vec3d original) {
        var active=request;
        if(active==null || active.server()!=null || !vehicle.getEntityWorld().isClient() || !vehicle.isAlive()
                || !vehicle.getUuid().equals(active.vehicle()) || !vehicle.isLogicalSideForUpdatingMovement())return original;
        var client=MinecraftClient.getInstance();
        if(!client.isOnThread() || !(vehicle.getControllingPassenger() instanceof ClientPlayerEntity local)
                || local!=client.player || local.getVehicle()!=vehicle || !local.getUuid().equals(active.rider())
                || vehicle.getEntityWorld()!=client.world || local.getEntityWorld().getRegistryKey()!=active.dimension())return original;
        if(!local.isAlive() || local.isSpectator() || vehicle.hasVehicle())return original;
        if (active.exit()) { local.stopRiding(); return original; }
        Vec3d velocity=motion(local,vehicle,active);
        if(active.turn())vehicle.setYaw(local.getYaw());
        if(original==vehicle.getVelocity())vehicle.setVelocity(velocity);
        return velocity;
    }

    private static boolean valid(ServerPlayerEntity host, Request active) {
        if (host == null || !active.server().isHost(host.getPlayerConfigEntry()) || !host.isAlive() || host.isSpectator()
                || host.getEntityWorld().getRegistryKey() != active.dimension()) return false;
        var vehicle = host.getVehicle();
        return vehicle != null && vehicle.isAlive() && !vehicle.hasVehicle()
                && vehicle.getControllingPassenger() == host && vehicle.getUuid().equals(active.vehicle());
    }

    private static boolean clear(Entity vehicle) {
        var world = vehicle.getEntityWorld();
        var bounds = vehicle.getBoundingBox();
        return world.isBlockSpaceEmpty(vehicle, bounds) && world.getEntityCollisions(vehicle, bounds).isEmpty();
    }

    private static void release() {
        if (ride == null) return;
        var vehicle = ride.vehicle;
        if (vehicle.isAlive() && !vehicle.isRemoved()) {
            if (ride.phasing && !clear(vehicle)) vehicle.setPosition(ride.lastClear);
            vehicle.setVelocity(Vec3d.ZERO);
            for (var passenger : vehicle.getPassengerList()) vehicle.updatePassengerPosition(passenger);
        }
        ride = null;
    }

    private record Request(IntegratedServer server, RegistryKey<World> dimension, UUID rider, UUID vehicle,
                           PlayerInput input,boolean ghost,float boatSpeed,float insideSpeed,float boatVertical,float fallSpeed,
                           int flySpeed,int flyVertical,boolean allVehicles,boolean height,boolean up,boolean down,
                           boolean phase, boolean turn, boolean exit) {}

    private static final class Ride {
        final IntegratedServer server;
        final Entity vehicle;
        Vec3d lastClear;
        boolean phasing;

        Ride(IntegratedServer server, Entity vehicle, Vec3d lastClear) {
            this.server = server;
            this.vehicle = vehicle;
            this.lastClear = lastClear;
        }
    }
}
