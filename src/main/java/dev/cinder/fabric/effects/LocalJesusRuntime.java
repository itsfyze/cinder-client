package dev.cinder.fabric.effects;

import dev.cinder.visuals.FreecamModule;
import dev.cinder.visuals.JesusModule;
import dev.cinder.visuals.JesusModule.FluidMode;
import dev.cinder.visuals.JesusModule.Rules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.EntityShapeContext;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.StriderEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.CollisionView;

public final class LocalJesusRuntime {
    private static final double ASCEND_SPEED = 0.11;
    private static volatile Session session;

    private LocalJesusRuntime() {}

    public static void register(JesusModule module) {
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            var server = client.getServer();
            var player = client.player;
            if (!module.enabled() || player == null || !player.isAlive()
                    || player.isSpectator() || !client.isWindowFocused()) {
                session = null;
                return;
            }

            if (server != null && server.isRemote()) server=null;
            var rules = module.rules();
            var previous = session;
            if (previous == null || previous.server() != server || previous.clientPlayer() != player
                    || previous.clientWorld() != client.world || !previous.rules().equals(rules)) {
                session = new Session(server, player, client.world, rules);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null) tick(client.player);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server instanceof IntegratedServer integrated && !integrated.isRemote()) {
                var host = integrated.getHostProfile();
                if (host != null) {
                    var player = server.getPlayerManager().getPlayer(host.id());
                    if (player != null) tick(player);
                }
            }
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> session = null);
    }

    private static Rules rules(Entity entity) {
        var active = session;
        if (active == null || !(entity instanceof PlayerEntity player)
                || !player.isAlive() || player.isSpectator()) return null;
        if (player instanceof ServerPlayerEntity host) {
            return active.server()!=null && !active.server().isRemote() && active.server().isOnThread() && host.getEntityWorld().getServer() == active.server()
                    && host.getEntityWorld().getRegistryKey() == active.dimension()
                    && active.playerId().equals(host.getUuid())
                    && active.server().isHost(host.getPlayerConfigEntry()) ? active.rules() : null;
        }
        return player == active.clientPlayer() && player.getEntityWorld() == active.clientWorld()
                && MinecraftClient.getInstance().isOnThread() ? active.rules() : null;
    }

    public static boolean powderSnow(Entity entity) {
        var rules = rules(entity);
        return rules != null && dev.cinder.acoff.SourceMovementBridge.side().jesus(rules).canWalkOnPowderSnow();
    }

    public static boolean canWalkOnFluid(Entity entity, FluidState fluid) {
        var rules = rules(entity);
        if (rules == null || entity.hasVehicle()) return false;
        var player = (PlayerEntity) entity;
        return dev.cinder.acoff.SourceMovementBridge.side().jesus(rules).canWalkOnFluid(player,input(player),fluid);
    }

    public static VoxelShape collisionShape(ShapeContext context, CollisionView world, BlockState state,
                                            BlockPos pos, VoxelShape original) {
        if (!(context instanceof EntityShapeContext entityContext)
                || !(entityContext.getEntity() instanceof PlayerEntity player)
                || world != player.getEntityWorld()) return original;

        var rules = rules(player);
        if (rules == null) return original;
        return dev.cinder.acoff.SourceMovementBridge.side().jesus(rules).collisionShape(player,input(player),state,pos,original);
    }

    private static net.minecraft.util.PlayerInput input(PlayerEntity player) {
        return player instanceof ServerPlayerEntity host ? host.getPlayerInput()
                : ((ClientPlayerEntity) player).input.playerInput;
    }

    private static void tick(PlayerEntity player) {
        var state = (MotionState) player;
        boolean bubbleColumn = state.cinder$consumeBubbleColumn();
        var rules = rules(player);
        if (rules == null) {state.cinder$setAscentTicks(2);return;}
        var donor=dev.cinder.acoff.SourceMovementBridge.side().jesus(rules);
        if (player.isSwimming() || player.getAbilities().flying
                || player.isTouchingWater() && !donor.waterShouldBeSolid(player,input(player))
                || player.isInLava() && !donor.lavaShouldBeSolid(player,input(player))) {
            state.cinder$setAscentTicks(2);return;
        }
        if(player.hasVehicle() && player.getEntityWorld().isClient() && !player.getVehicle().isLogicalSideForUpdatingMovement())return;
        state.cinder$setAscentTicks(donor.onPostTick(player,input(player),bubbleColumn,state.cinder$ascentTicks()));
    }

    public interface MotionState {
        void cinder$markBubbleColumn();
        boolean cinder$consumeBubbleColumn();
        int cinder$ascentTicks();
        void cinder$setAscentTicks(int ticks);
    }

    private record Session(IntegratedServer server, ClientPlayerEntity clientPlayer,
                           net.minecraft.client.world.ClientWorld clientWorld, Rules rules,
                           java.util.UUID playerId, net.minecraft.registry.RegistryKey<net.minecraft.world.World> dimension) {
        private Session(IntegratedServer server, ClientPlayerEntity player,
                        net.minecraft.client.world.ClientWorld world, Rules rules) {
            this(server, player, world, rules, player.getUuid(), player.getEntityWorld().getRegistryKey());
        }
    }
}
