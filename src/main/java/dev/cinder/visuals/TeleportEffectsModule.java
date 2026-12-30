package dev.cinder.visuals;
import dev.cinder.visuals.VisualContext.*;
import java.util.*;
public final class TeleportEffectsModule extends VisualModule {
 public enum Scope{ALL,SELF}
 public Scope scope=Scope.ALL;
 public boolean departure=true,arrival=true,pearlAccents=true,particles=true;
 public float duration=1.5f,size=1f,intensity=1f,distance=64f;
 private record Portal(Vec3 pos,long since,boolean arrival){}
 private final Deque<Portal> portals=new ArrayDeque<>();
 @Override public String id(){return "teleport_effects";}
 @Override public void clear(){portals.clear();}
 @Override public void event(VisualEvent e,VisualContext c,VisualRenderer r){
  if(e.position()==null||e.position().distanceSq(c.camera())>distance*distance||duration<=0)return;
  if(e.type()==VisualEvent.Type.PEARL_IMPACT&&pearlAccents){
   r.ring(e.position(),size*.7f,.05f,EffectMath.PURPLE,Math.clamp(intensity,0,1));
   if(particles)EffectMath.burst(r,e.position(),10,.28f,(int)(duration*600),EffectMath.CYAN,e.timestampMs(),.08);
   return;
  }
  boolean isArrival=e.type()==VisualEvent.Type.TELEPORT_ARRIVAL;
  if((isArrival&&arrival)||(!isArrival&&departure&&e.type()==VisualEvent.Type.TELEPORT_DEPARTURE)){
   if(portals.size()>=32)portals.removeFirst();
   portals.add(new Portal(e.position(),c.nowMs(),isArrival));
   if(particles)EffectMath.burst(r,e.position(),18,.35f,(int)(duration*1000),
           EffectMath.PURPLE,e.timestampMs(),.11*intensity);
  }
 }
 @Override public void frame(VisualContext c,VisualRenderer r){
  while(!portals.isEmpty()&&c.nowMs()-portals.peekFirst().since()>=duration*1000)portals.removeFirst();
  for(Portal p:portals){float t=clamp((c.nowMs()-p.since())/(duration*1000),0,1);
   float radius=size*(p.arrival()?1-t:t);
   r.ring(p.pos(),Math.max(.02f,radius),.06f,EffectMath.CYAN,(1-t)*clamp(intensity,0,1));}
 }
}
