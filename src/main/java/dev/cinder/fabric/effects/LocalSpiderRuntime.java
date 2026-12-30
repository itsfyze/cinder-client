package dev.cinder.fabric.effects;

import dev.cinder.visuals.SpiderModule;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.integrated.IntegratedServer;

public final class LocalSpiderRuntime {
    private LocalSpiderRuntime() {}

    public static void register(SpiderModule spider) {
        var active = new AtomicReference<Climb>();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            var server = client.getServer();
            var player = client.player;
            if (!spider.enabled() || player == null
                    || !player.isAlive() || player.isSpectator() || player.hasVehicle()) {
                active.set(null);
                return;
            }
            var dimension = player.getEntityWorld().getRegistryKey();
            var previous = active.get();
            if (server == null || server.isRemote()) active.set(null);
            else if (previous == null || previous.server() != server || previous.dimension() != dimension
                    || previous.speed() != spider.climbSpeed) {
                active.set(new Climb(server, dimension, spider.climbSpeed));
            }
            dev.cinder.acoff.SourceMovementBridge.side().climb(player, player.horizontalCollision, spider.climbSpeed);
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> active.set(null));
        spider.setDisableListener(() -> active.set(null));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            var climb = active.get();
            if (climb == null || climb.server() != server || climb.server().isRemote()) return;
            for (var player : server.getPlayerManager().getPlayerList()) {
                if (climb.server().isHost(player.getPlayerConfigEntry())
                        && climb.dimension() == player.getEntityWorld().getRegistryKey()) {
                    var input = player.getPlayerInput();
                    boolean moving = input.forward() != input.backward() || input.left() != input.right();
                    var bounds = player.getBoundingBox().expand(0.025, 0, 0.025);
                    boolean touchingWall = moving && !player.getEntityWorld().isBlockSpaceEmpty(player, bounds);
                    dev.cinder.acoff.SourceMovementBridge.side().climb(player, touchingWall, climb.speed());
                }
            }
        });
    }

    private record Climb(IntegratedServer server,
                         net.minecraft.registry.RegistryKey<net.minecraft.world.World> dimension,
                         float speed) {}
}
