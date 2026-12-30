package dev.cinder.visuals;
import java.util.List;
public record VisualContext(long nowMs,float partialTick,Vec3 camera,PlayerState self,List<EntityState> entities) {
 public record Vec3(double x,double y,double z){
  public Vec3 add(double a,double b,double c){return new Vec3(x+a,y+b,z+c);}
  public Vec3 add(Vec3 p){return add(p.x,p.y,p.z);}
  public Vec3 sub(Vec3 p){return add(-p.x,-p.y,-p.z);}
  public Vec3 mul(double k){return new Vec3(x*k,y*k,z*k);}
  public double distanceSq(Vec3 p){double dx=x-p.x,dy=y-p.y,dz=z-p.z;return dx*dx+dy*dy+dz*dz;}
  public double distance(Vec3 p){return Math.sqrt(distanceSq(p));}
  public Vec3 mix(Vec3 p,double t){return add(p.sub(this).mul(t));}
 }
 public record PlayerState(Vec3 position,Vec3 velocity,boolean grounded,float yaw,float pitch,float swing,float moveAmount){}
 public enum Kind{PLAYER,ITEM,PROJECTILE,PEARL,ARROW,ROCKET,WIND_CHARGE,OTHER}
 public record EntityState(int id,Kind kind,Vec3 position,Vec3 previousPosition,Vec3 velocity,String displayName,
                           float health,float maxHealth,int totemPops,boolean friend,boolean holdingShield,boolean grounded,boolean ownedBySelf){}
}

