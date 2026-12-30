package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Port of Forge AutoWeapon. Finds the best main-hand weapon in hotbar slots 0..8
 * while a target is under the cursor, then restores the original slot.
 */
public final class AutoWeaponModule extends VisualModule {
    public boolean onlyWhenHoldingDown = true;
    public boolean restorePreviousSlot = true;
    private int previousSlot = -1, selectedSlot = -1;
    private boolean manualOverride;
    private net.minecraft.client.network.ClientPlayerEntity slotOwner;

    @Override public String id() { return "auto_weapon"; }

    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) { clear(); return; }
        if (client.currentScreen != null || !(client.crosshairTarget instanceof EntityHitResult) ||
                (onlyWhenHoldingDown && !client.options.attackKey.isPressed())) {
            restore();
            return;
        }
        if (!HotbarCoordinator.acquire(this, this::restore, () ->
                client.player == slotOwner && previousSlot >= 0 &&
                (manualOverride || client.player.getInventory().getSelectedSlot() != selectedSlot))) return;
        var inventory = client.player.getInventory();
        int current = inventory.getSelectedSlot();
        if (previousSlot < 0) {
            slotOwner = client.player;
            previousSlot = current;
            selectedSlot = current;
        } else if (current != selectedSlot) {
            manualOverride = true;
            selectedSlot = current;
        }
        if (manualOverride) return;

        int bestSlot = current;
        double bestDamage = damage(inventory.getStack(current));
        for (int slot = 0; slot < 9; slot++) {
            double candidate = damage(inventory.getStack(slot));
            if (candidate > bestDamage + .001) {
                bestDamage = candidate;
                bestSlot = slot;
            }
        }
        if (bestSlot != current) inventory.setSelectedSlot(bestSlot);
        selectedSlot = bestSlot;
    }

    private static double damage(ItemStack stack) {
        if (stack.isEmpty()) return 1.0;
        AttributeModifiersComponent modifiers = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) return 1.0;
        return modifiers.applyOperations(EntityAttributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
    }

    private void restore() {
        HotbarCoordinator.release(this);
        var client = MinecraftClient.getInstance();
        if (client.player != null && client.player == slotOwner && restorePreviousSlot && !manualOverride && previousSlot >= 0 &&
                client.player.getInventory().getSelectedSlot() == selectedSlot) {
            client.player.getInventory().setSelectedSlot(previousSlot);
        }
        previousSlot = -1;
        selectedSlot = -1;
        slotOwner = null;
        manualOverride = false;
    }

    @Override public void clear() { restore(); }
}



