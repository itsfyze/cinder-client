package dev.cinder.visuals;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

/**
 * Selects the best mining tool without fighting the user's hotbar changes.
 * Selection delay, restoration delay and whole-inventory search are independent settings.
 */
public final class AutoToolModule extends VisualModule {
    public boolean restorePreviousSlot = true;
    public int maxDelayMs = 50;
    public int restoreDelayMs = 250;
    public boolean searchEntireInventory = false;

    private int previousSlot = -1;
    private int selectedSlot = -1;
    private BlockPos block;
    private long beganNanos;
    private long restoreDueNanos;
    private boolean manualOverride;
    private ClientPlayerEntity slotOwner;

    // Optional one-at-a-time SWAP via the player screen handler, never a silent client-only inventory edit.
    private int borrowedInventorySlot = -1;
    private int borrowedHotbarSlot = -1;
    private ItemStack displacedStack;
    private net.minecraft.item.Item borrowedItem;

    @Override public String id() { return "auto_tool"; }

    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || (slotOwner != null && slotOwner != mc.player)) {
            finish();
            return;
        }

        boolean mining = mc.currentScreen == null && mc.options.attackKey.isPressed() &&
                mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK &&
                !mc.world.getBlockState(hit.getBlockPos()).isAir() &&
                mc.world.getBlockState(hit.getBlockPos()).getHardness(mc.world, hit.getBlockPos()) >= 0;

        if (!mining) {
            if (previousSlot < 0) return;
            if (manualOverride || mc.player.getInventory().getSelectedSlot() != selectedSlot ||
                    mc.currentScreen != null || !restorePreviousSlot || restoreDelayMs <= 0) {
                finish();
                return;
            }
            if (restoreDueNanos == 0) {
                restoreDueNanos = System.nanoTime() + Math.clamp(restoreDelayMs, 0, 2000) * 1_000_000L;
            }
            if (System.nanoTime() >= restoreDueNanos) finish();
            return;
        }

        restoreDueNanos = 0; // New mining activity cancels a pending restoration.
        BlockPos pos = ((BlockHitResult) mc.crosshairTarget).getBlockPos();
        BlockState state = mc.world.getBlockState(pos);
        if (!HotbarCoordinator.acquire(this, this::finish, () ->
                mc.player == slotOwner && previousSlot >= 0 &&
                (manualOverride || mc.player.getInventory().getSelectedSlot() != selectedSlot))) return;

        var inventory = mc.player.getInventory();
        int current = inventory.getSelectedSlot();
        if (previousSlot < 0) {
            slotOwner = mc.player;
            previousSlot = current;
            selectedSlot = current;
        } else if (selectedSlot != current) {
            manualOverride = true;
            selectedSlot = current;
        }

        if (!pos.equals(block)) {
            block = pos.toImmutable();
            beganNanos = System.nanoTime();
        }
        if (manualOverride || (System.nanoTime() - beganNanos) / 1_000_000L < Math.clamp(maxDelayMs, 0, 2000)) return;

        int bestSlot = current;
        double bestScore = score(inventory.getStack(current), state);
        for (int i = 0; i < 9; i++) {
            double next = score(inventory.getStack(i), state);
            if (next > bestScore + .001) { bestScore = next; bestSlot = i; }
        }

        // Opt-in search beyond the hotbar. Only borrow when the normal player handler is active.
        // Never stack multiple swaps or mutate an open container's slot layout.
        int bestInventorySlot = -1;
        if (searchEntireInventory && borrowedInventorySlot < 0 && mc.interactionManager != null &&
                mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
            for (int i = 9; i < 36; i++) {
                double next = score(inventory.getStack(i), state);
                if (next > bestScore + .001) {
                    bestScore = next;
                    bestInventorySlot = i;
                }
            }
        }
        if (bestInventorySlot >= 0) {
            // Swap with the selected hotbar slot. The original stack is preserved in the inventory.
            // Require the cursor to be empty so this cannot interfere with an inventory drag.
            if (mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                borrowedInventorySlot = bestInventorySlot;
                borrowedHotbarSlot = current;
                displacedStack = inventory.getStack(current).copy();
                borrowedItem = inventory.getStack(bestInventorySlot).getItem();
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId,
                        bestInventorySlot, current, SlotActionType.SWAP, mc.player);
                selectedSlot = current;
            }
        } else {
            if (bestSlot != current) inventory.setSelectedSlot(bestSlot);
            selectedSlot = bestSlot;
        }
    }

    private static double score(ItemStack stack, BlockState state) {
        if (stack.isEmpty()) return 1;
        double speed = stack.getMiningSpeedMultiplier(state);
        return speed + (stack.isSuitableFor(state) ? .1 : 0);
    }

    private void restoreBorrowed(MinecraftClient mc) {
        if (borrowedInventorySlot < 0 || borrowedHotbarSlot < 0) return;
        if (mc.player != null && mc.player == slotOwner && mc.interactionManager != null &&
                mc.player.currentScreenHandler == mc.player.playerScreenHandler &&
                mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
            var inv = mc.player.getInventory();
            // Only undo the swap when the displaced original is still where we placed it
            // and the borrowed tool has not been replaced with some other item.
            if (displacedStack != null && ItemStack.areEqual(inv.getStack(borrowedInventorySlot), displacedStack) &&
                    inv.getStack(borrowedHotbarSlot).isOf(borrowedItem)) {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId,
                        borrowedInventorySlot, borrowedHotbarSlot, SlotActionType.SWAP, mc.player);
            }
        }
    }

    private void finish() {
        HotbarCoordinator.release(this);
        var mc = MinecraftClient.getInstance();
        restoreBorrowed(mc);
        if (restorePreviousSlot && !manualOverride && previousSlot >= 0 && mc.player != null &&
                mc.player == slotOwner && mc.player.getInventory().getSelectedSlot() == selectedSlot) {
            mc.player.getInventory().setSelectedSlot(previousSlot);
        }
        previousSlot = -1;
        selectedSlot = -1;
        slotOwner = null;
        block = null;
        beganNanos = 0;
        restoreDueNanos = 0;
        manualOverride = false;
        borrowedInventorySlot = -1;
        borrowedHotbarSlot = -1;
        displacedStack = null;
        borrowedItem = null;
    }

    @Override public void clear() { finish(); }
}
