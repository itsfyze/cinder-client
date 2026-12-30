package dev.cinder.visuals;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

/**
 * Forge InvMove adaptation for 1.21.11.
 * Only simulates local bound movement-key state while supported screens are open.
 * Never forces a key while chat, binding capture, search or color input is active.
 */
public final class InvMoveModule extends VisualModule {
    /** Allow movement in ordinary handled inventory screens by default. */
    public boolean onlyClickGui = false;
    private boolean injected;
    private static InvMoveModule activeInstance;
    private static boolean clickGuiMovementAllowed;
    public InvMoveModule() { activeInstance = this; }
    public static void setClickGuiMovementAllowed(boolean allowed) { clickGuiMovementAllowed = allowed; }

    /**
     * Called before KeyboardInput snapshots the bindings. END_CLIENT_TICK runs too late for
     * physical movement keys on some screens, even when the binding state is changed correctly.
     */
    public static void refreshForInput() {
        if (activeInstance != null && activeInstance.enabled()) activeInstance.refresh(MinecraftClient.getInstance());
    }

    private boolean allowed(MinecraftClient mc) {
        if (!mc.isWindowFocused() || mc.player == null || mc.world == null) return false;
        var screen = mc.currentScreen;
        boolean cinderGui = screen != null &&
                (screen instanceof dev.cinder.dropdown.client.ui.DropdownScreen dropdown && !dropdown.capturesKeyboard()
                || "dev.cinder.fabric.CinderClickGui".equals(screen.getClass().getName())) &&
                clickGuiMovementAllowed;
        return cinderGui || (!onlyClickGui && screen instanceof HandledScreen<?>);
    }

    private void refresh(MinecraftClient mc) {
        if (!allowed(mc)) { clear(); return; }
        update(mc.options.forwardKey, mc);
        update(mc.options.backKey, mc);
        update(mc.options.leftKey, mc);
        update(mc.options.rightKey, mc);
        update(mc.options.jumpKey, mc);
        update(mc.options.sneakKey, mc);
        injected = true;
    }
    @Override public String id() { return "inv_move"; }

    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        refresh(MinecraftClient.getInstance());
    }

    private static void update(KeyBinding binding, MinecraftClient mc) {
        int key = KeyBindingHelper.getBoundKeyOf(binding).getCode();
        binding.setPressed(key >= 0 && InputUtil.isKeyPressed(mc.getWindow(), key));
    }

    @Override public void clear() {
        if (!injected) return;
        injected = false;
        var mc = MinecraftClient.getInstance();
        if (mc.currentScreen == null && mc.isWindowFocused()) {
            update(mc.options.forwardKey, mc);
            update(mc.options.backKey, mc);
            update(mc.options.leftKey, mc);
            update(mc.options.rightKey, mc);
            update(mc.options.jumpKey, mc);
        } else {
            mc.options.forwardKey.setPressed(false);
            mc.options.backKey.setPressed(false);
            mc.options.leftKey.setPressed(false);
            mc.options.rightKey.setPressed(false);
            mc.options.jumpKey.setPressed(false);
        }
        if (mc.isWindowFocused()) update(mc.options.sneakKey, mc);
        else mc.options.sneakKey.setPressed(false);
    }
}


