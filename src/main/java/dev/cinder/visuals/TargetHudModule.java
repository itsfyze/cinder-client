package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;

/** Target HUD state is sourced from real hit events, with a short live crosshair preview. */
public final class TargetHudModule extends VisualModule {
    public enum Style { CINDER, COMPACT, CLASSIC }
    public Style style = Style.CINDER;
    public int x = 10, y = 155;
    public float hudScale = .8f, backgroundOpacity = .48f, animationSpeed = 12f;
    public boolean showHead = true, showHealth = true, showDistance = true, showArmor = true, preview = false;
    public float fadeTimeSeconds = 3f;
    private int targetEntityId = -1;
    private long lastTargetAt;
    private net.minecraft.client.world.ClientWorld lastWorld;

    @Override public String id() { return "target_hud"; }
    @Override public void clear() { targetEntityId = -1; lastTargetAt = 0; lastWorld = null; }
    @Override public void event(VisualEvent event, VisualContext context, VisualRenderer renderer) {
        if (event.type() == VisualEvent.Type.HIT && event.entityId() > 0) {
            var client = MinecraftClient.getInstance();
            lastWorld = client == null ? null : client.world;
            targetEntityId = event.entityId();
            lastTargetAt = System.nanoTime() / 1_000_000L;
        }
    }
    public LivingEntity currentTarget(MinecraftClient client) {
        if (client.world == null || client.player == null) { clear(); return null; }
        if (lastWorld != client.world) { targetEntityId = -1; lastWorld = client.world; }
        long now = System.nanoTime() / 1_000_000L;
        if (client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity player &&
            player != client.player && player.isAlive() && !player.isSpectator()) {
            targetEntityId = player.getId(); lastTargetAt = now;
        }
        if (targetEntityId >= 0 && now - lastTargetAt < (long)(Math.clamp(fadeTimeSeconds, 1f, 10f) * 1000)) {
            var target = client.world.getEntityById(targetEntityId);
            if (target instanceof LivingEntity living && living.isAlive() && living != client.player) return living;
        }
        targetEntityId = -1;
        return preview ? client.player : null;
    }
}
