package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Box;

/** Sober/Anubis Jump and Jump If conditions, with Cinder's original edge option.
 * Requests the normal vanilla jump input before movement, never changes velocity or keys directly.
 */
public final class AutoJumpModule extends VisualModule {
    public enum CooldownMode { TICKS, FORGE_MILLISECONDS }
    public enum JumpIf { ALWAYS, WALKING, SPRINTING, EDGE }
    public JumpIf jumpIf = JumpIf.ALWAYS;
    public boolean cancelWhenShifting = true;
    public int cooldownTicks = 10;
    public CooldownMode cooldownMode = CooldownMode.TICKS;
    private long lastJump = Long.MIN_VALUE;
    private long lastJumpNanos = Long.MIN_VALUE;
    private Object owner, world;
    @Override public String id() { return "auto_jump"; }
    @Override public void clear() { lastJump = Long.MIN_VALUE; lastJumpNanos = Long.MIN_VALUE; owner=null;world=null; }

    public boolean request(MinecraftClient client,boolean forward,boolean back,boolean left,boolean right,boolean physicalJump,boolean sneak,boolean sprint) {
        var p=client.player;
        if(!enabled() || p==null || client.world==null){clear();return false;}
        if(owner!=p || world!=client.world){clear();owner=p;world=client.world;}
        if(physicalJump || client.currentScreen!=null || client.getOverlay()!=null || !client.isWindowFocused()
                || !p.isAlive() || p.isSpectator() || p.getAbilities().flying || p.hasVehicle()
                || p.isClimbing() || p.isTouchingWater() || p.isInLava() || p.isGliding() || !p.isOnGround()
                || cancelWhenShifting && (sneak || p.isSneaking()))return false;
        boolean moving=forward!=back || left!=right;
        if(jumpIf==JumpIf.WALKING && !moving || jumpIf==JumpIf.SPRINTING && (!moving || !(sprint || p.isSprinting())))return false;
        if(jumpIf==JumpIf.EDGE){
            if(!moving)return false;
            double side=(right?1:0)-(left?1:0),front=(forward?1:0)-(back?1:0),len=Math.hypot(side,front);
            double yaw=Math.toRadians(p.getYaw()),reach=p.getWidth()*.5+.14;
            double x=p.getX()+(side*Math.cos(yaw)-front*Math.sin(yaw))/len*reach;
            double z=p.getZ()+(side*Math.sin(yaw)+front*Math.cos(yaw))/len*reach;
            Box probe=new Box(x-.055,p.getY()-.48,z-.055,x+.055,p.getY()-.005,z+.055);
            if(client.world.getBlockCollisions(p,probe).iterator().hasNext())return false;
        }
        long tick=client.world.getTime(),now=System.nanoTime();
        if(lastJump!=Long.MIN_VALUE && tick==lastJump)return false;
        if(cooldownMode==CooldownMode.TICKS && lastJump!=Long.MIN_VALUE && tick>=lastJump && tick-lastJump<Math.clamp(cooldownTicks,0,40))return false;
        if(cooldownMode==CooldownMode.FORGE_MILLISECONDS && lastJumpNanos!=Long.MIN_VALUE && now-lastJumpNanos<10_000_000L)return false;
        lastJump=tick;lastJumpNanos=now;return true;
    }
}
