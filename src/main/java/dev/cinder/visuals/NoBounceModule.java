package dev.cinder.visuals;
/** Applies to Cinder's hotbar animation hook only. Does not change combat or server state. */
public final class NoBounceModule extends VisualModule {
 @Override public String id(){return "no_bounce";}
 /** Cinder should use this to suppress hotbar equip bobbing at rendering time. */
 public boolean suppressHotbarBobbing(){return enabled();}
}
