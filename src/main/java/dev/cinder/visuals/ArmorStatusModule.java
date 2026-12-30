package dev.cinder.visuals;

/** Visual settings for the actual player armor-item HUD renderer. */
public final class ArmorStatusModule extends VisualModule {
    public int x = 10, y = 225;
    public float scale = .75f;
    public boolean showDurability = true, showPercent = true, showHand = false;
    @Override public String id() { return "armor_status"; }
    public static int remaining(int maxDamage, int damage) { return Math.max(0, maxDamage - damage); }
    public static int percent(int maxDamage, int damage) { return maxDamage <= 0 ? 100 : Math.round(remaining(maxDamage, damage) * 100f / maxDamage); }
}
