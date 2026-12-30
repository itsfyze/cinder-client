package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.hit.HitResult;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 1.21.11 port of Cinder Forge's Right Clicker item filters and repeat timing.
 *
 * Vanilla MinecraftClient.doItemUse() is the sole owner of interactions,
 * including hand order, swing feedback and placement packets. This module
 * never calls interactBlock, interactItem, or fabricates click/key events.
 */
public final class RightClickerModule extends VisualModule {
    public float minCps = 12f, maxCps = 16f;
    public int rightClickDelayMs = 85;
    public boolean onlyBlocks = false, preferFastPlace = false, allowEat = true, allowBow = true;
    public boolean ignoreRods = true, noBlockSword = true, experienceBottles = false;
    private int performed;

    @Override public String id() { return "right_clicker"; }
    @Override public void clear() { /* No synthetic input or pending click to clear. */ }
    public int performed() { return performed; }

    /** Original Forge item restrictions, adjusted for Fabric's item components. */
    public static boolean allowed(ItemStack stack, boolean blocksOnly, boolean allowFood,
                                  boolean allowBow, boolean ignoreRods) {
        return allowed(stack, blocksOnly, allowFood, allowBow, ignoreRods, false);
    }

    public static boolean allowed(ItemStack stack, boolean blocksOnly, boolean allowFood,
                                  boolean allowBow, boolean ignoreRods, boolean allowExperienceBottles) {
        if (stack == null || stack.isEmpty()) return false;
        if (blocksOnly && !(stack.getItem() instanceof BlockItem) &&
                !(allowExperienceBottles && stack.isOf(Items.EXPERIENCE_BOTTLE))) return false;
        if (!allowFood && stack.getComponents().contains(DataComponentTypes.FOOD)) return false;
        if (!allowBow && (stack.isOf(Items.BOW) || stack.isOf(Items.CROSSBOW))) return false;
        if (ignoreRods && stack.isOf(Items.FISHING_ROD)) return false;
        return true;
    }

    /** Only blocks require a block target; thrown XP bottles also work when aiming into air. */
    public boolean eligibleItemAndTarget(ItemStack stack, HitResult target) {
        if (stack == null || stack.isEmpty()) return false;
        boolean experienceBottle = stack.isOf(Items.EXPERIENCE_BOTTLE);
        if (experienceBottle && !experienceBottles) return false;
        if (!experienceBottle && !(stack.getItem() instanceof BlockItem)) return false;
        if (!experienceBottle && (target == null || target.getType() != HitResult.Type.BLOCK)) return false;
        return allowed(stack, onlyBlocks, allowEat, allowBow, ignoreRods, experienceBottles) &&
                (!noBlockSword || !stack.isIn(ItemTags.SWORDS));
    }

    /**
     * A vanilla right-click already happened; select its next allowed repeat
     * interval without issuing a second interaction from a module tick.
     * The 1.21.11 client schedules uses on game ticks, not Forge 1.8.9 key
     * presses. Additional clicks are NEVER dispatched from here.
     */
    public int vanillaRepeatCooldown(MinecraftClient mc, ItemStack stack, int cooldown,
                                     boolean fastPlaceEnabled, boolean autoPlaceEnabled) {
        if (!enabled() || mc == null || mc.player == null || mc.world == null ||
                mc.currentScreen != null || !mc.isWindowFocused() ||
                mc.player.isSpectator() || mc.player.isUsingItem() ||
                !mc.options.useKey.isPressed() || autoPlaceEnabled ||
                !eligibleItemAndTarget(stack, mc.crosshairTarget) ||
                (preferFastPlace && fastPlaceEnabled)) return cooldown;

        long interval = LeftClickerModule.intervalMs(
                minCps, maxCps, ThreadLocalRandom.current().nextDouble());
        long delayMs = Math.max(Math.clamp(rightClickDelayMs, 0, 500), interval);
        performed++;
        return Math.clamp((int) Math.ceil(delayMs / 50.0), 1, 20);
    }
}
