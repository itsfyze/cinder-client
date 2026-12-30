package dev.cinder.visuals;
public final class BackAccessoriesModule extends VisualModule {
 public enum Mode{SHARD_WINGS,OTHER}
 public enum Head{CROWN,NONE}
 public Mode mode=Mode.SHARD_WINGS;
 public Head head=Head.CROWN;
 public boolean oniMask=false,replaceElytra=true;
 public float size=1f,opacity=.95f,glow=1f,motion=1f;
 @Override public String id(){return "back_accessories";}
}
