package dev.cinder.fabric.effects;

import dev.cinder.visuals.LocalAttributeModules.AttributeModule;
import dev.cinder.visuals.VisualRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.Identifier;
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.World;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;

public final class LocalAttributeRuntime {
    private LocalAttributeRuntime() {}

    public static void register(VisualRegistry registry) {
        var rules = registry.all().stream().filter(AttributeModule.class::isInstance)
                .map(AttributeModule.class::cast)
                .map(module -> new Rule(module, Identifier.of("cinder", module.id()))).toList();
        var values = new double[rules.size()];
        var published = new AtomicReference<Snapshot>();
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            var player = client.player;
            if (player == null) {
                published.set(null);
                return;
            }
            var server = client.getServer();
            boolean remote = server == null || server.isRemote();
            boolean active = player.isAlive() && !player.isSpectator();
            for (int index = 0; index < rules.size(); index++) {
                var rule = rules.get(index);
                var module = rule.module();
                double factor = active && module.enabled() ? module.factor() : 1;
                if (remote && active && module instanceof dev.cinder.visuals.LocalAttributeModules.FastBreak fb
                        && fb.enabled() && fb.mode == dev.cinder.visuals.LocalAttributeModules.FastBreak.Mode.Haste) {
                    factor = 1.0 + Math.max(0, fb.haste) * 0.2;
                }
                values[index] = factor;
                // Prediction and the synchronized modifier share an ID, so a host update replaces it.
                apply(player, rule, factor);
            }
            if (remote || !active) {
                published.set(null);
                return;
            }
            var previous = published.get();
            var dimension = player.getEntityWorld().getRegistryKey();
            if (previous == null || previous.server() != server || previous.dimension() != dimension
                    || !Arrays.equals(previous.values(), values)) {
                published.set(new Snapshot(server, dimension, values.clone()));
            }
        });
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            if (!(server instanceof IntegratedServer integrated)) return;
            var profile = integrated.getHostProfile();
            if (profile == null) return;
            var player = integrated.getPlayerManager().getPlayer(profile.id());
            if (player == null || !integrated.isHost(player.getPlayerConfigEntry())) return;
            var state = published.get();
            boolean active = state != null && state.server() == integrated && !integrated.isRemote()
                    && player.getEntityWorld().getRegistryKey() == state.dimension()
                    && player.isAlive() && !player.isSpectator();
            for (int index = 0; index < rules.size(); index++) {
                apply(player, rules.get(index), active ? state.values()[index] : 1);
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> published.set(null));
    }

    private record Snapshot(IntegratedServer server, RegistryKey<World> dimension, double[] values) {}

    private static void apply(PlayerEntity player, Rule rule, double factor) {
        EntityAttributeInstance attribute = player.getAttributeInstance(rule.module().attribute());
        if (attribute == null) return;
        var current = attribute.getModifier(rule.id());
        if (current != null && (factor == 1 || current.value() != factor - 1)) attribute.removeModifier(rule.id());
        if (factor != 1 && !attribute.hasModifier(rule.id())) {
            attribute.addTemporaryModifier(new EntityAttributeModifier(rule.id(), factor - 1,
                    EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private record Rule(AttributeModule module, Identifier id) {}
}
