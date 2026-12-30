package dev.cinder.visuals;

import dev.cinder.visuals.VisualContext.*;
/** Integrates via Cinder's dropped-item render hook; no vanilla item physics is modified here. */
public final class ItemPhysicsModule extends VisualModule {
 public boolean physics=true,landing=true,restingGlow=true,pickupEffects=true;
 public float spinSpeed=1f,intensity=1f,distance=40f;
 @Override public String id(){return "item_physics";}
 @Override public void tick(VisualContext c,VisualRenderer r){
  if(c.entities()==null)return;
  int budget=0;
  for(EntityState e:c.entities()){
   if(e.kind()!=Kind.ITEM||e.position()==null||e.position().distanceSq(c.camera())>distance*distance)continue;
   if(++budget>120)break;
   if(restingGlow&&e.velocity().distanceSq(new Vec3(0,0,0))<.002){
    r.particle(e.position().add(0,.04,0),new Vec3(0,0,0),EffectMath.PURPLE,.20f,350);
   }
  }
 }
 @Override public void event(VisualEvent e,VisualContext c,VisualRenderer r){
  if(pickupEffects&&e.type()==VisualEvent.Type.ITEM_PICKUP&&e.position()!=null)
   EffectMath.burst(r,e.position(),8,.22f,350,EffectMath.CYAN,e.timestampMs(),.05);
 }
}
