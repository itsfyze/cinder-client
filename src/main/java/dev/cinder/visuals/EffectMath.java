package dev.cinder.visuals;
import java.util.Random;
import dev.cinder.visuals.VisualContext.Vec3;
public final class EffectMath {
 private EffectMath(){}
 public static final int PURPLE=0xFFAA83EF,CYAN=0xFF68C9EF,WHITE=0xFFFFFFFF;
 public static void burst(VisualRenderer r,Vec3 p,int count,float size,int ms,int color,long seed,double speed){
  Random random=new Random(seed);
  for(int i=0;i<Math.min(256,Math.max(0,count));i++){
   double angle=random.nextDouble()*Math.PI*2,h=random.nextDouble()*2-1,k=Math.sqrt(Math.max(0,1-h*h));
   r.particle(p,new Vec3(Math.cos(angle)*k*speed,h*speed,Math.sin(angle)*k*speed),color,size,ms);
  }
 }
 public static void circle(VisualRenderer r,Vec3 center,double radius,int segments,float width,int color,float alpha){
  int count=Math.max(12,Math.min(128,segments));
  Vec3 prev=center.add(radius,0,0);
  for(int i=1;i<=count;i++){double a=2*Math.PI*i/count;Vec3 next=center.add(Math.cos(a)*radius,0,Math.sin(a)*radius);
   r.line(prev,next,width,color,alpha);prev=next;}
 }
}
