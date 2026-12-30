package dev.cinder.visuals;

import net.minecraft.item.BlockItem;
import net.minecraft.entity.player.PlayerInventory;

/** Count actual available block stacks in the hotbar, independent of Bridger activation. */
public final class BlockCounterModule extends VisualModule {
    public int x = 0, y = 18;
    public boolean nearCrosshair = true, includeInventory = false, showStackCount = false;
    @Override public String id() { return "block_counter"; }
    public static int blocks(PlayerInventory inv, boolean includeInventory) {
        int count = 0;
        int slots = includeInventory ? 36 : 9;
        for (int i = 0; i < slots; i++) {
            var stack = inv.getStack(i);
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem) count += stack.getCount();
        }
        return count;
    }
}
