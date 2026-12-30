package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

public final class WeatherNotifierModule extends VisualModule {
    public boolean rain = true;
    public boolean thunder = true;
    public boolean clear = true;

    private int state = -1;
    private int settle;

    @Override public String id() { return "weather_notifier"; }

    @Override public void clear() {
        state = -1;
        settle = 0;
    }

    public void update(MinecraftClient client) {
        if (!enabled() || client.world == null || client.player == null) return;
        int now = client.world.isThundering() ? 2 : client.world.isRaining() ? 1 : 0;
        String notice = observe(now);
        if (notice != null) client.player.sendMessage(Text.literal(notice), false);
    }

    public String observe(int now) {
        if (state < 0) {
            state = now;
            settle = 40;
        } else if (settle > 0) {
            settle--;
            state = now;
        } else if (now != state) {
            int previous = state;
            state = now;
            if (now == 2 && thunder) return "A thunderstorm started.";
            if (now == 1 && previous == 0 && rain) return "It started raining.";
            if (now == 0 && clear) return "The weather cleared up.";
        }
        return null;
    }
}
