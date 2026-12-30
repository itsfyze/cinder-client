package dev.cinder.visuals;
/** Speed hook only. Cinder's existing totem-pop animation mixin needs to read durationScale(). */
public final class TotemAnimationModule extends VisualModule {
 public float speed=2f;
 @Override public String id(){return "totem_animation";}
 public float durationScale(){return enabled()?1f/Math.max(.1f,speed):1f;}
}
