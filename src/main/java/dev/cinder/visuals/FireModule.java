package dev.cinder.visuals;
public final class FireModule extends VisualModule {
 public enum Mode{INFERNO,NORMAL}
 public enum Quality{HIGH,BALANCED,LOW}
 public Mode mode=Mode.INFERNO;public Quality quality=Quality.HIGH;
 public float height=.54f,speed=1f,glow=.35f,embers=.55f,heatShimmer=.45f;
 public float opacity=.9f;
 public int customColor=0xffffffff;
 public int range=100;
 @Override public String id(){return "fire";}
}
