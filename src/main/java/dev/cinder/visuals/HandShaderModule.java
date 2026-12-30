package dev.cinder.visuals;
public final class HandShaderModule extends VisualModule {
 public enum Mode{OUTLINE}
 public Mode mode=Mode.OUTLINE;
 public boolean swingTrails=true;
 public float trailLength=.18f,trailWidth=1f,trailOpacity=.65f;
 public int radius=15;
 public float lineWidth=1f,glow=.70f,brightness=.80f,fill=0f,materialStrength=1f,textureDetail=.15f;
 @Override public String id(){return "hand_shader";}
}
