package dev.cinder.visuals;
public final class HitEffectModule extends VisualModule {
 public int amount=12,lifespanTicks=18;
 public boolean physics=true,totemPop=true;
 @Override public String id(){return "hit_effect";}
 @Override public void event(VisualEvent e,VisualContext c,VisualRenderer r){
  boolean hit=e.type()==VisualEvent.Type.HIT;
  if(!(hit||(totemPop&&e.type()==VisualEvent.Type.TOTEM_POP))||e.position()==null)return;
  EffectMath.burst(r,e.position(),amount,.45f,lifespanTicks*50,
                   hit?EffectMath.CYAN:EffectMath.PURPLE,e.timestampMs()+e.entityId(),physics?.16:0);
 }
}
