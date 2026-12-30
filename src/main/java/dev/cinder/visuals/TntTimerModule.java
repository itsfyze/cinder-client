package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.TntEntity;

/** World-space primed TNT countdown based on live fuse time, never guessed from placement. */
public final class TntTimerModule extends VisualModule {
    public float distance = 48f, scale = 1f;
    public boolean seconds = true, warningColor = true;
    @Override public String id() { return "tnt_timer"; }
    public static String remaining(int fuse, boolean seconds) {
        return seconds ? String.format(java.util.Locale.ROOT, "TNT %.1fs", Math.max(0, fuse) / 20f)
            : "TNT " + Math.max(0, fuse) + "t";
    }
    @Override public void frame(VisualContext context, VisualRenderer renderer) {
        var client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) return;
        int shown = 0;
        for (var e : client.world.getEntities()) {
            if (!(e instanceof TntEntity tnt)) continue;
            if (e.squaredDistanceTo(client.player) > Math.pow(Math.clamp(distance, 1, 128), 2)) continue;
            int fuse = tnt.getFuse();
            int color = warningColor && fuse < 20 ? 0xFFFF5555 : 0xFFFFD978;
            renderer.label(new VisualContext.Vec3(e.getX(), e.getY() + e.getHeight() + .4, e.getZ()),
                remaining(fuse, seconds), Math.clamp(scale, .5f, 2.5f), color, true);
            if (++shown >= 48) break;
        }
    }
}
