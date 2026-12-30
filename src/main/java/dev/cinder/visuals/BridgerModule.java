package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BlockItem;
import net.minecraft.util.math.Box;

public final class BridgerModule extends VisualModule {
    public enum Mode { PREDICTIVE, LEGACY, ORIGINAL_PREDICTIVE }
    public enum Selection { LARGEST, FIRST }
    public enum CountMode { HOTBAR, TOTAL }
    public Mode mode = Mode.PREDICTIVE;
    public Selection selection = Selection.LARGEST;
    public CountMode countMode = CountMode.TOTAL;
    public boolean autoShift = true, requireShiftHold = false, shiftOnJump = false;
    public boolean blocksOnly = true, lookDown = true, backwardOnly = true;
    public boolean autoSwitch = true, restoreSlot = true, showBlockCount = true;
    public int minimumPitch = 70, maximumPitch = 85, minShiftMs = 140, maxShiftMs = 200;
    private long sneakUntil;
    private long supportSince = Long.MIN_VALUE;
    private Object supportWorld, supportPlayer;
    private Mode supportMode;
    private net.minecraft.client.network.ClientPlayerEntity slotOwner;
    private int originalSlot = -1, selectedSlot = -1;
    private boolean manualOverride, active;
    @Override public String id() { return "bridger"; }
    @Override public void clear() { sneakUntil = 0; supportSince=Long.MIN_VALUE;supportWorld=null;supportPlayer=null;supportMode=null;active = false; SneakInputCoordinator.release(this); restore(); }

    public boolean active() { return active; }
    public int blockCount() {
        var p = MinecraftClient.getInstance().player;
        if (p == null) return 0;
        if (countMode == CountMode.HOTBAR) {
            var held = p.getMainHandStack();
            return held.getItem() instanceof BlockItem ? held.getCount() : 0;
        }
        int total = 0, end = 36;
        for (int slot = 0; slot < end; slot++) {
            var stack = p.getInventory().getStack(slot);
            if (stack.getItem() instanceof BlockItem) total += stack.getCount();
        }
        return total;
    }

    private void restore() {
        HotbarCoordinator.release(this);
        var p = MinecraftClient.getInstance().player;
        if (p != null && p == slotOwner && restoreSlot && !manualOverride && originalSlot >= 0 &&
                p.getInventory().getSelectedSlot() == selectedSlot) p.getInventory().setSelectedSlot(originalSlot);
        originalSlot = selectedSlot = -1; slotOwner = null; manualOverride = false;
    }

    private void selectBlock(net.minecraft.client.network.ClientPlayerEntity p) {
        var inv = p.getInventory();
        if (slotOwner != null && (slotOwner != p || inv.getSelectedSlot() != selectedSlot)) {
            manualOverride = true; restore();
            manualOverride = true;
        }
        if (!autoSwitch || MinecraftClient.getInstance().options.attackKey.isPressed()) {
            if (slotOwner != null) restore();
            return;
        }
        if (manualOverride || inv.getStack(inv.getSelectedSlot()).getItem() instanceof BlockItem) return;
        int best = -1, amount = 0;
        for (int slot = 0; slot < 9; slot++) {
            var stack = inv.getStack(slot);
            if (stack.getItem() instanceof BlockItem && !stack.isEmpty() && stack.getCount() > amount) {
                best = slot; amount = stack.getCount();
                if (selection == Selection.FIRST) break;
            }
        }
        if (best < 0) { if (slotOwner != null) restore(); return; }
        if (!HotbarCoordinator.acquire(this, this::restore, () ->
                slotOwner != null && MinecraftClient.getInstance().player == slotOwner &&
                        slotOwner.getInventory().getSelectedSlot() != selectedSlot)) return;
        if (originalSlot < 0) { slotOwner = p; originalSlot = inv.getSelectedSlot(); }
        inv.setSelectedSlot(best); selectedSlot = best;
    }

    public void updateInput(boolean forward, boolean back, boolean left, boolean right, boolean physicalSneak) {
        var mc = MinecraftClient.getInstance();
        var p = mc.player;
        if (!enabled() || !autoShift || p == null || mc.world == null || mc.currentScreen != null || mc.getOverlay()!=null || !mc.isWindowFocused() || !p.isAlive() ||
            p.isSpectator() || p.getAbilities().flying || p.hasVehicle() || p.isClimbing() || p.isTouchingWater() ||
            (requireShiftHold && !physicalSneak) ||
            (lookDown && (p.getPitch() < Math.min(minimumPitch, maximumPitch) || p.getPitch() > Math.max(minimumPitch, maximumPitch))) ||
            (backwardOnly && !back) || (!forward && !back && !left && !right) || (!p.isOnGround() && !shiftOnJump)) {
            clear(); return;
        }
        if(supportWorld!=mc.world || supportPlayer!=p || supportMode!=mode){
            sneakUntil=0;supportSince=Long.MIN_VALUE;SneakInputCoordinator.release(this);
            if(supportPlayer!=p)restore();
            supportWorld=mc.world;supportPlayer=p;supportMode=mode;
        }
        selectBlock(p);
        if (blocksOnly && !(p.getMainHandStack().getItem() instanceof BlockItem)) {
            active = false; sneakUntil = 0; supportSince=Long.MIN_VALUE; SneakInputCoordinator.release(this); return;
        }
        active = true;
        double sideways = (right ? 1 : 0) - (left ? 1 : 0);
        double front = (forward ? 1 : 0) - (back ? 1 : 0);
        double len = Math.hypot(sideways, front);
        if (len == 0) { clear(); return; }
        double yaw = Math.toRadians(p.getYaw());
        double dx = (sideways * Math.cos(yaw) - front * Math.sin(yaw)) / len;
        double dz = (sideways * Math.sin(yaw) + front * Math.cos(yaw)) / len;
        boolean stable=mode==Mode.PREDICTIVE, original=mode==Mode.ORIGINAL_PREDICTIVE;
        double lead=stable?p.getWidth()*.5+.14:original?.35:0;
        var velocity=p.getVelocity();
        double x=p.getX()+dx*lead+(original?velocity.x:0);
        double z=p.getZ()+dz*lead+(original?velocity.z:0);
        double radius=stable?.055:.08,depth=stable?.48:.12;
        Box probe=new Box(x-radius,p.getY()-depth,z-radius,x+radius,p.getY()-.005,z+radius);
        boolean unsupported = !mc.world.getBlockCollisions(p, probe).iterator().hasNext();
        long now = System.nanoTime();
        if (mode == Mode.LEGACY && unsupported) {
            int lo = Math.clamp(Math.min(minShiftMs, maxShiftMs), 0, 280);
            int hi = Math.clamp(Math.max(minShiftMs, maxShiftMs), 0, 280);
            int duration = java.util.concurrent.ThreadLocalRandom.current().nextInt(lo, hi + 1);
            sneakUntil = now + duration * 1_000_000L;
        }
        if(stable){
            // The fixed foot probe does not move backward when crouching slows velocity.
            // Keep one tick of support confirmation before releasing a previous edge request.
            long tick=mc.world.getTime();
            if(unsupported)supportSince=Long.MIN_VALUE;
            else if(supportSince==Long.MIN_VALUE || tick<supportSince)supportSince=tick;
            boolean wasRequested= SneakInputCoordinator.requestedBy(this);
            SneakInputCoordinator.setPhysicalOverride(this,false);
            SneakInputCoordinator.setRequested(this,unsupported || wasRequested && tick-supportSince<1);
        } else {
            SneakInputCoordinator.setPhysicalOverride(this,requireShiftHold && physicalSneak);
            SneakInputCoordinator.setRequested(this,unsupported || (mode==Mode.LEGACY && now<sneakUntil));
        }
    }
}
