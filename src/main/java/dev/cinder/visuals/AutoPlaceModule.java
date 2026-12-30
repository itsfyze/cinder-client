package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BlockItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

public final class AutoPlaceModule extends VisualModule {
    public boolean holdRight = true, topAndBottom = false;
    public int delayTicks = 2;
    private BlockPos lastTarget;
    private long nextTick;
    private long retryTick;
    private long vanillaUseTick = Long.MIN_VALUE;
    private Object world,owner;
    @Override public String id() { return "auto_place"; }
    @Override public void clear() { lastTarget = null; nextTick = 0; retryTick = 0; vanillaUseTick = Long.MIN_VALUE;world=null;owner=null; }
    public void vanillaUse(long tick) {
        var mc=MinecraftClient.getInstance();
        if(world!=mc.world || owner!=mc.player){clear();world=mc.world;owner=mc.player;}
        vanillaUseTick=tick;
    }
    public static boolean mayRetry(long now, long retryAt, boolean emptyDestination) {
        return now >= retryAt && emptyDestination;
    }
    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        var mc = MinecraftClient.getInstance(); var p = mc.player;
        if(world!=mc.world || owner!=p){clear();world=mc.world;owner=p;}
        var freecam=FreecamModule.instance;
        if (p == null || mc.world == null || mc.interactionManager == null || mc.currentScreen != null ||
            mc.getOverlay()!=null || !mc.isWindowFocused() || !p.isAlive() || p.isSpectator() || (freecam!=null && freecam.active()) ||
            p.getAbilities().flying || !(p.getMainHandStack().getItem() instanceof BlockItem) ||
            (holdRight && !mc.options.useKey.isPressed()) ||
            !(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK ||
            (!topAndBottom && (hit.getSide() == Direction.UP || hit.getSide() == Direction.DOWN)) ||
            mc.world.getBlockState(hit.getBlockPos()).isAir() || !mc.world.getFluidState(hit.getBlockPos()).isEmpty()) {
            return;
        }
        BlockPos target = hit.getBlockPos().offset(hit.getSide());
        if (mc.world.getTime() < nextTick || mc.world.getTime() == vanillaUseTick) return;
        if (target.equals(lastTarget) && !mayRetry(mc.world.getTime(), retryTick,
                mc.world.getBlockState(target).isAir())) return;
        var result = mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
        nextTick = mc.world.getTime() + Math.clamp(delayTicks, 1, 30);
        if (result.isAccepted()) {
            p.swingHand(Hand.MAIN_HAND); lastTarget = target.toImmutable();
            retryTick = mc.world.getTime() + 20;
        }
    }
}
