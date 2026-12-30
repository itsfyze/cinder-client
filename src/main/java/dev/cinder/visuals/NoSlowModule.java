package dev.cinder.visuals;

public final class NoSlowModule extends VisualModule {
    /** 0% slowdown means full movement while using an item. */
    public int slowPercent = 0;
    @Override public String id() { return "no_slow"; }
}
