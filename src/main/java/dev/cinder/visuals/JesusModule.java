package dev.cinder.visuals;

public final class JesusModule extends VisualModule {
    public enum FluidMode { Solid, Ignore }

    public boolean powderSnow = true;
    public FluidMode waterMode = FluidMode.Solid;
    public boolean dipIfBurning = true;
    public boolean waterDipOnSneak = true;
    public boolean waterDipOnFall = true;
    public int waterDipFallHeight = 4;
    public FluidMode lavaMode = FluidMode.Solid;
    public boolean dipIfResistant = true;
    public boolean lavaDipOnSneak = true;
    public boolean lavaDipOnFall = true;
    public int lavaDipFallHeight = 4;

    @Override public String id() { return "jesus"; }

    public Rules rules() {
        return new Rules(powderSnow, waterMode, dipIfBurning, waterDipOnSneak, waterDipOnFall, waterDipFallHeight,
                lavaMode, dipIfResistant, lavaDipOnSneak, lavaDipOnFall, lavaDipFallHeight);
    }

    public record Rules(boolean powderSnow, FluidMode waterMode, boolean dipIfBurning, boolean waterDipOnSneak,
                        boolean waterDipOnFall, int waterDipFallHeight, FluidMode lavaMode, boolean dipIfResistant,
                        boolean lavaDipOnSneak, boolean lavaDipOnFall, int lavaDipFallHeight) {}
}
