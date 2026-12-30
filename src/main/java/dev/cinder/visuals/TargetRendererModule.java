package dev.cinder.visuals;
import dev.cinder.visuals.VisualContext.*;
import java.util.ArrayDeque;
public final class TargetRendererModule extends VisualModule {
 public enum Mode{GHOST}
 public Mode mode=Mode.GHOST;public float size=1f,speed=1f,trailLength=.45f,intensity=1f;
 /** Existing Cinder target module sets this; never chooses a target itself. */
 public int targetEntityId=-1;
 private record Sample(Vec3 position,long time){}
 private final ArrayDeque<Sample> trail=new ArrayDeque<>();
 private int tracked=-1;
 private long lastSeen;
 @Override public String id(){return "target_renderer";}
 @Override public void clear(){targetEntityId=-1;tracked=-1;trail.clear();}
 @Override public void frame(VisualContext c,VisualRenderer r){
  if(targetEntityId<0||c.entities()==null){
   if(c.nowMs()-lastSeen>125)trail.clear();
   return;
  }
  if(tracked!=targetEntityId){trail.clear();tracked=targetEntityId;}
  for(EntityState e:c.entities()){
   if(e.id()!=targetEntityId||e.position()==null||e.health()<=0)continue;
   lastSeen=c.nowMs();
   float pulse=(float)(.8+.2*Math.sin(c.nowMs()/1000.0*speed*4));
   r.ring(e.position().add(0,.08,0),size*pulse,.035f,EffectMath.PURPLE,clamp(intensity,0f,1f));
   if(trailLength>0){
    long life=Math.max(1L,(long)(trailLength*1000));
    while(!trail.isEmpty()&&c.nowMs()-trail.peekFirst().time()>=life)trail.removeFirst();
    Vec3 point=e.position().add(0,.1,0);
    Sample last=trail.peekLast();
    if(last!=null&&last.position().distanceSq(point)>64){trail.clear();last=null;}
    if(last==null||(c.nowMs()-last.time()>=30&&last.position().distanceSq(point)>.0025)){
     if(trail.size()>=48)trail.removeFirst();
     trail.addLast(new Sample(point,c.nowMs()));
    }
    Sample prior=null;
    for(Sample sample:trail){
     if(prior!=null)r.line(prior.position(),sample.position(),.055f,EffectMath.CYAN,
         clamp((1-(c.nowMs()-prior.time())/(float)life)*intensity*.75f,0f,1f));
     prior=sample;
    }
   }else trail.clear();
   return;
  }
  trail.clear();
 }
}
