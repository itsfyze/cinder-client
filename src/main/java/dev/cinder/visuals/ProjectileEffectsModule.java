package dev.cinder.visuals;
import dev.cinder.visuals.VisualContext.*;
public final class ProjectileEffectsModule extends VisualModule {
 private static final Vec3 ORIGIN=new Vec3(0,0,0);
 public enum Mode{GHOST,SPARKS}public enum Scope{ALL,SELF}
 public Mode mode=Mode.GHOST;public Scope scope=Scope.ALL;
 public boolean pearls=true,arrows=true,rockets=true,throwables=true,windCharges=true,particles=true,impacts=true;
 public float size=1f,trailLength=.65f,intensity=1f;
 @Override public String id(){return "projectile_effects";}
 public boolean accepts(Kind k,boolean ownedBySelf){return (scope==Scope.ALL||ownedBySelf)&&switch(k){
  case PEARL->pearls;case ARROW->arrows;case ROCKET->rockets;
  case WIND_CHARGE->windCharges;case PROJECTILE->throwables;default->false;};}
 @Override public void frame(VisualContext c,VisualRenderer r){
  if(!particles||intensity<=0||trailLength<=0||c.entities()==null)return;int count=0;
  for(EntityState e:c.entities()){
   if(!accepts(e.kind(),e.ownedBySelf())||e.position()==null)continue;
   if(e.position().distanceSq(c.camera())>96*96)continue;
   if(e.grounded()||e.velocity().distanceSq(ORIGIN)<1e-6)continue;
   Vec3 from=e.position().sub(e.velocity().mul(trailLength*1.5));
   r.line(from,e.position(),Math.max(.01f,size*.04f),
                          mode==Mode.GHOST?EffectMath.CYAN:EffectMath.PURPLE,Math.max(0,Math.min(1,intensity)));
   if(++count>150)break;
  }
 }
 @Override public void event(VisualEvent e,VisualContext c,VisualRenderer r){
  if(!impacts||e.type()!=VisualEvent.Type.PROJECTILE_IMPACT||e.position()==null||intensity<=0)return;
  int color=(mode==Mode.GHOST?EffectMath.CYAN:EffectMath.PURPLE)&0xffffff;
  color|=Math.round(Math.clamp(intensity,0,1)*255)<<24;
  EffectMath.burst(r,e.position(),10,.35f*size,450,color,e.timestampMs(),.09*intensity);
 }
}

