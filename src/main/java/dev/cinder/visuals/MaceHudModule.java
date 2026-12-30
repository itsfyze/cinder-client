package dev.cinder.visuals;

public final class MaceHudModule extends VisualModule {
    public boolean showCooldown = true;
    public boolean showFallDistance = true;
    public boolean showSmashReadiness = true;
    public boolean onlyShowWhileHoldingMace = true;
    public float scale = 1f;
    public boolean background = true;
    public boolean useThemeColor = true;
    public int hudColor = 0xFF7A18;

    @Override public String id() { return "mace_hud"; }
}
