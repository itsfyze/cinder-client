package dev.cinder.visuals;

import net.minecraft.item.BlockItem;
import net.minecraft.item.EggItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SnowballItem;

public final class FastPlaceModule extends VisualModule {
    public int delayTicks = 0, projectileDelayTicks = 2;
    // Independent opt-in for throwable XP bottles; existing block defaults are unchanged.
    public boolean blocksOnly = true, separateProjectileDelay = true, experienceBottles = false;

    @Override public String id() { return "fast_place"; }

    /** Modify only vanilla's subsequent right-use cooldown; never send extra use packets. */
    public int adjustedCooldown(ItemStack stack, int vanilla) {
        if (!enabled() || stack == null || stack.isEmpty()) return vanilla;
        if (stack.isOf(Items.EXPERIENCE_BOTTLE)) {
            // Preserve FastPlace's existing unrestricted behavior when blocksOnly is off.
            return (experienceBottles || !blocksOnly) ? Math.clamp(delayTicks, 0, 4) : vanilla;
        }
        if (!blocksOnly || stack.getItem() instanceof BlockItem)
            return Math.clamp(delayTicks, 0, 4);
        if (separateProjectileDelay && (stack.getItem() instanceof EggItem || stack.getItem() instanceof SnowballItem))
            return Math.clamp(projectileDelayTicks, 0, 4);
        return vanilla;
    }
}
