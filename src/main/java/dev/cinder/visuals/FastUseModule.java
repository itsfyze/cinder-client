package dev.cinder.visuals;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class FastUseModule extends VisualModule {
    public enum Mode { All, XpBottles }

    public Mode mode = Mode.All;

    @Override public String id() { return "fast_use"; }

    public boolean appliesTo(ItemStack mainHand, ItemStack offHand) {
        return enabled() && (mode == Mode.All || mainHand.isOf(Items.EXPERIENCE_BOTTLE)
                || offHand.isOf(Items.EXPERIENCE_BOTTLE));
    }
}
