package dev.cinder.visuals;
public final class AnimationsModule extends VisualModule {
 public enum Style { VANILLA, CLEAN, CLASSIC, FLOW, SNAPPY, SLASH, SPIN }
 public enum Hands{BOTH,MAIN_HAND,OFF_HAND}
 public Style style=Style.CLEAN;
 public Hands hands=Hands.BOTH;
 public float swingSpeed=.72f,swingSize=1f;
 public boolean smoothSwitch=true;
 public float switchDepth=.13f;
 public boolean motion=true;
 public float cameraSway=.65f,walkSway=.45f,landing=.60f,idleMotion=.46f;
 public boolean viewmodel=false;
 public record Pose(float translateX,float translateY,float translateZ,
                    float pitch,float yaw,float roll){}
 @Override public String id(){return "animations";}
 public Pose calculate(double seconds,float swingProgress,float walkPhase,float walkAmount,float landingProgress){
  if(!enabled())return new Pose(0,0,0,0,0,0);
  double swing=Math.sin(Math.PI*Math.clamp(swingProgress,0f,1f))*swingSize;
  double walk=Math.sin(walkPhase)*walkAmount*walkSway;
  double idle=Math.sin(seconds*1.7)*idleMotion;
  double land=Math.sin(Math.PI*Math.clamp(landingProgress,0f,1f))*landing;
  return new Pose((float)(walk*.04),(float)(idle*.012-land*.022),(float)(-swing*.08),
         (float)(walk*.8),(float)(-swing*18),(float)(swing*35));
 }

 public record Swing(double x, double y, double z, double pitch, double yaw, double roll, double pivot) {}

 public Swing swingPose(double progress) {
  double t = Math.clamp(progress, 0, 1);
  double size = Math.clamp(swingSize, 0, 3);
  double envelope = Math.pow(Math.sin(Math.PI * t), 2);
  double oscillation = Math.sin(2 * Math.PI * t) * envelope;
  double arc = Math.sin(Math.sqrt(t) * Math.PI) * smooth(t / .06);
  double twist = -20 * Math.sin(t * t * Math.PI);
  return switch (style) {
   case VANILLA -> new Swing(0, 0, 0, 0, 0, 0, 0);
   case CLEAN -> new Swing(0, 0, 0, -80 * arc * size, twist * size, -10 * arc * size, 45);
   case CLASSIC -> new Swing(-.4 * arc * size, .2 * Math.sin(Math.sqrt(t) * 2 * Math.PI) * smooth(t / .06) * size,
       -.2 * Math.sin(t * Math.PI) * smooth(t / .06) * size, -80 * arc * size, twist * size, -20 * arc * size, 45);
   case FLOW -> {
    double peak = pulse(t, .43);
    yield new Swing((-.075 * peak + .035 * oscillation) * size, -.065 * envelope * size,
        -.1 * peak * size, -48 * peak * size, -18 * oscillation * size, (-24 * peak + 9 * oscillation) * size, 0);
   }
   case SNAPPY -> {
    double peak = pulse(t, .25) * size;
    yield new Swing(-.035 * peak, -.025 * peak, -.14 * peak, -54 * peak, -8 * peak, -11 * peak, 0);
   }
   case SLASH -> {
    double peak = pulse(t, .36);
    yield new Swing(-.18 * peak * size, (.04 * peak - .025 * oscillation) * size, -.065 * peak * size,
        -23 * peak * size, -38 * peak * size, -62 * peak * size, 0);
   }
   case SPIN -> {
    double peak = pulse(t, .48);
    yield new Swing(-.035 * envelope * size, .07 * envelope * size, -.09 * envelope * size,
        -32 * peak * size, 22 * oscillation * size, -145 * peak * size, 0);
   }
  };
 }

 private static double smooth(double t) {
  t = Math.clamp(t, 0, 1);
  return t * t * (3 - 2 * t);
 }

 private static double pulse(double t, double peak) {
  return t < peak ? smooth(t / peak) : 1 - smooth((t - peak) / (1 - peak));
 }

 /**
  * Use Minecraft's actual swing phase rather than starting a second wall-clock animation.
  * The previous timer could still be mid-swing when a short air hit ended, causing the
  * next pose to jump. Vanilla already tracks swing progress for the rendered hand.
  */
 public Swing advanceSwing(boolean mainHand, float input, long nanos) {
  double vanilla = Math.clamp(Float.isFinite(input) ? input : 0f, 0f, 1f);
  double speed = Math.clamp(swingSpeed, 0f, 2.5f);
  if (speed == 0) return swingPose(0);
  // A monotonic time warp retains both endpoints: no stale pose when a swing ends.
  return swingPose(1.0 - Math.pow(1.0 - vanilla, speed));
 }
}
