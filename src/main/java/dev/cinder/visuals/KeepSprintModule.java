package dev.cinder.visuals;

public final class KeepSprintModule extends VisualModule {
    /** Preserve speed and sprint by default; optional slowdown and sprint reset remain configurable. */
    public int slowPercent = 0;
    public boolean stopSprint = false;
    @Override public String id() { return "keep_sprint"; }
}
