package dev.cinder.visuals;

/**
 * Client-only clock display. Server/world time is never modified.
 * This replaces the sky-time presentation rather than sending any time packets.
 */
public final class TimeChangerModule extends VisualModule {
    public enum Preset { SUNRISE, DAY, SUNSET, NIGHT, MIDNIGHT, CUSTOM }
    public Preset preset = Preset.DAY;
    public int customTime = 6000;
    public boolean smoothTransitions = true;
    private double displayed = Double.NaN;
    private long lastNanos = 0;

    @Override public String id() { return "time_changer"; }
    @Override public void clear() { displayed = Double.NaN; lastNanos = 0; }

    public long overrideTime(long vanilla) {
        if (!enabled()) return vanilla;
        long now = System.nanoTime();
        if (Double.isNaN(displayed)) displayed = Math.floorMod(vanilla, 24000L);
        double desired = preset == Preset.CUSTOM ? Math.clamp(customTime, 0, 23999) :
                switch (preset) {
                    case SUNRISE -> 23000;
                    case DAY -> 6000;
                    case SUNSET -> 12000;
                    case NIGHT -> 13000;
                    case MIDNIGHT -> 18000;
                    case CUSTOM -> 6000;
                };
        if (!smoothTransitions) displayed = desired;
        else {
            double seconds = lastNanos == 0 ? 0 : Math.clamp((now - lastNanos) / 1e9, 0, .1);
            double diff = (desired - displayed + 36000) % 24000 - 12000;
            displayed = (displayed + diff * (1 - Math.exp(-seconds * 5)) + 24000) % 24000;
        }
        lastNanos = now;
        return vanilla - Math.floorMod(vanilla, 24000L) + (long) displayed;
    }
}
