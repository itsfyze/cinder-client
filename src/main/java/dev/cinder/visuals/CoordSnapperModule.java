package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.world.World;

public final class CoordSnapperModule extends VisualModule {
    private boolean reported;

    @Override public String id() { return "coord_snapper"; }

    @Override public void clear() { reported = false; }

    public void update(MinecraftClient client) {
        var player = client.player;
        var world = client.world;
        if (!enabled() || player == null || world == null) return;
        if (!player.isDead() && player.getHealth() > 0) {
            reported = false;
        } else if (!reported) {
            reported = true;
            var pos = player.getBlockPos();
            var dim = world.getRegistryKey();
            String dimension = dim.equals(World.NETHER) ? "Nether" : dim.equals(World.END) ? "End"
                    : dim.equals(World.OVERWORLD) ? "Overworld" : dim.getValue().toString();
            player.sendMessage(Text.literal("You died at %d %d %d in the %s."
                    .formatted(pos.getX(), pos.getY(), pos.getZ(), dimension)), false);
        }
    }
}
