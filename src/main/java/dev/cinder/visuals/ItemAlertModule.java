package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Announces real nearby player hotbar changes with rate limiting and world reset. */
public final class ItemAlertModule extends VisualModule {
    public float distance = 28f;
    public int durationMs = 2600;
    public boolean onlyThreats = true, showPlayer = true, showItem = true;
    private final Map<UUID, String> held = new HashMap<>();
    private String alert = "";
    private long expires;
    private net.minecraft.client.world.ClientWorld world;

    @Override public String id() { return "item_alert"; }
    @Override public void clear() { held.clear(); alert = ""; expires = 0; world = null; }
    public String alertText() { return System.nanoTime() / 1_000_000L < expires ? alert : ""; }
    public static boolean important(ItemStack item) {
        return !item.isEmpty() && (item.isIn(ItemTags.SWORDS) || item.isOf(Items.BOW) ||
            item.isOf(Items.CROSSBOW) || item.isOf(Items.TNT) || item.isOf(Items.FIRE_CHARGE) ||
            item.isOf(Items.ENDER_PEARL));
    }
    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        var mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) { clear(); return; }
        if (world != mc.world) { held.clear(); alert = ""; world = mc.world; }
        long now = System.nanoTime() / 1_000_000L;
        var current = new java.util.HashSet<UUID>();
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player || other.isSpectator() || other.isRemoved()) continue;
            if (other.squaredDistanceTo(mc.player) > Math.pow(Math.clamp(distance, 1f, 128f), 2)) continue;
            current.add(other.getUuid());
            ItemStack stack = other.getMainHandStack();
            String itemId = stack.isEmpty() ? "empty" : net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).toString();
            String previous = held.put(other.getUuid(), itemId);
            if (previous != null && !previous.equals(itemId) && !stack.isEmpty() &&
                (!onlyThreats || important(stack))) {
                alert = (showPlayer ? other.getName().getString() + ": " : "") +
                        (showItem ? stack.getName().getString() : "item changed");
                expires = now + Math.clamp(durationMs, 500, 8000);
            }
        }
        held.keySet().retainAll(current);
    }
}
