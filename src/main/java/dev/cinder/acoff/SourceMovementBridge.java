package dev.cinder.acoff;

import dev.cinder.acoff.source.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;

/** Candidate 18: Cinder retains settings IDs, authority and owner lifetimes.
 * The mapped donor classes own their original settings objects and algorithms.
 * Server and client delegates are separate; no global donor activation is used
 * to grant permissions. Calls originate only in existing authorized runtimes.
 */
public final class SourceMovementBridge {
    private static final ThreadLocal<SourceMovementBridge> SIDE = ThreadLocal.withInitial(SourceMovementBridge::new);
    private final Speed speed = new Speed();
    private final FlySpeed flySpeed = new FlySpeed();
    private final Fly fly = new Fly();
    private final EntitySpeed entitySpeed = new EntitySpeed();
    private final NoJumpDelay jump = new NoJumpDelay();
    private final FastUse use = new FastUse();
    private final Spider spider = new Spider();
    private final Reach reach = new Reach();
    private final TridentBoost trident = new TridentBoost();
    private final SpeedMine mine = new SpeedMine();
    private final Jesus jesus = new Jesus();
    private final BoatNoclip boatNoclip = new BoatNoclip();
    private final Boatfly boatfly = new Boatfly();
    private dev.cinder.visuals.JesusModule.Rules lastJesusRules;
    private PlayerEntity speedOwner;
    private Object speedWorld;
    private boolean speedActive;

    private SourceMovementBridge() {}
    public static SourceMovementBridge side() { return SIDE.get(); }
    public static void clearSide() {
        SourceMovementBridge b = SIDE.get();
        b.stopSpeed();
        b.flySpeed.onGameLeft();
        SIDE.remove();
    }
    private void stopSpeed() {
        if(speedActive) speed.onDisable();
        speedActive=false;speedOwner=null;speedWorld=null;
    }
    public void configureSpeed(PlayerEntity player,String mode,float vanilla,float strafe,boolean liquids,boolean sneaking,boolean ground) {
        if(speedOwner!=player || speedWorld!=player.getEntityWorld()) stopSpeed();
        speed.configure(mode,vanilla,strafe,liquids,sneaking,ground);
        if(!speedActive) {
            speedOwner=player;speedWorld=player.getEntityWorld();speedActive=true;
            speed.onEnable();
        }
    }
    public void tickSpeed(PlayerEntity player) { if(speedActive) speed.onPreTick(player); }
    public void disableSpeed() { stopSpeed(); }
    public Vec3d speedMove(PlayerEntity player,PlayerInput input,Vec3d motion) {
        return speed.onSelfMove(player,input,motion);
    }
    public Vec3d ride(PlayerEntity rider,PlayerInput input,Entity vehicle,Vec3d movement,float speed,boolean ground,boolean water) {
        entitySpeed.configure(speed,ground,water);
        if(!entitySpeed.appliesTo(vehicle)) return movement;
        Vec3d h=EntityControlVehicleHook.horizontalVelocity(rider,input,entitySpeed.horizontalSpeed());
        return new Vec3d(h.x,vehicle.getVelocity().y,h.z);
    }
    public static Vec3d horizontal(PlayerEntity player,PlayerInput input,double bps) {
        return EntityControlVehicleHook.horizontalVelocity(player,input,bps);
    }
    public int rearm(int vanilla,int cooldown,int variance) {
        jump.configure(cooldown,variance);
        return jump.rearm(vanilla);
    }
    public int fastUse(PlayerEntity player,int cooldown,String mode) {
        use.configure(FastUse.Mode.valueOf(mode));
        return use.onTick(player,cooldown);
    }
    public void climb(PlayerEntity player,boolean touchingWall,float climbSpeed) {
        if(!player.isAlive() || player.isSpectator() || player.hasVehicle()) return;
        spider.configure(climbSpeed);
        spider.onPostTick(player,touchingWall);
    }
    public void boostElytra(PlayerEntity player,boolean forward,int max,int acceleration,boolean hold) {
        flySpeed.configure(true,max,acceleration,hold,false,250);
        flySpeed.onTick(player,forward);
    }
    public void grantFlight(net.minecraft.server.network.ServerPlayerEntity player,float speed) { fly.configure(speed); fly.onPostTick(player); }
    public float creativeSpeed(int percent) {
        flySpeed.configure(false,45,6,true,true,percent);
        return flySpeed.creativeSpeed();
    }
    public void configureReach(int entityExtra, int blockExtra) { reach.configure(entityExtra, blockExtra); }
    public double entityExtra() { return reach.entityExtra(); }
    public double blockExtra() { return reach.blockExtra(); }
    public SpeedMine mine(String mode,int speed,int haste,boolean delay) {
        mine.configure(SpeedMine.Mode.valueOf(mode),speed,haste,delay);
        return mine;
    }
    public Jesus jesus(dev.cinder.visuals.JesusModule.Rules rules) {
        if (!rules.equals(lastJesusRules)) {jesus.configure(rules);lastJesusRules=rules;}
        return jesus;
    }
    public Vec3d boatMovement(net.minecraft.entity.vehicle.AbstractBoatEntity boat,PlayerEntity player,PlayerInput input,float speed,float inside,float vertical,float fall,boolean jump,boolean down) {
        boatNoclip.configure(speed,inside,vertical,fall);
        return boatNoclip.boatMovement(boat,player,input,jump,down);
    }
    public Vec3d vehicleMovement(PlayerEntity player,PlayerInput input,int speed,int vertical,boolean phase,boolean turn,boolean all,boolean height,boolean up,boolean down) {
        boatfly.configure(speed,vertical,phase,turn,all);
        return boatfly.movement(player,input,height,up,down);
    }
    public boolean dryRiptide(boolean allowed) {
        trident.configureOutOfWater(allowed);
        trident.setEnabledSilently(allowed);
        return trident.allowOutOfWater();
    }
    public double trident(float value) {
        trident.configure(value);
        trident.setEnabledSilently(true);
        return trident.riptideMultiplier();
    }
}

