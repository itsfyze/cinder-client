package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Modern version of Cinder's Forge Spectator Detector.
 * Only uses the actual client-visible spectator state, rather than
 * treating invisible players with flight as confirmed spectators.
 */
public final class SpectatorDetectorModule extends VisualModule {
    private final Set<UUID> announced = new HashSet<>();
    @Override public String id() { return "spectator_detector"; }
    @Override public void clear() { announced.clear(); }

    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) return;
        if (client.player.age % 20 != 0) return;
        Set<UUID> present = new HashSet<>();
        for (PlayerEntity player : client.world.getPlayers()) {
            if (player == client.player || !player.isSpectator()) continue;
            UUID playerId = player.getUuid();
            present.add(playerId);
            if (announced.add(playerId)) {
                client.inGameHud.getChatHud().addMessage(Text.literal(
                        "§6[Cinder] §f" + player.getName().getString() +
                        " §eis in spectator mode nearby."));
            }
        }
        announced.retainAll(present);
    }
}
