package dev.cinder.visuals;

import dev.cinder.fabric.effects.AttackInputTracker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.AxeItem;
import net.minecraft.registry.tag.ItemTags;
import dev.cinder.fabric.mixin.AttackInputMixin;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;
import java.util.concurrent.ThreadLocalRandom;

/** Forge Clicker settings with Minecraft's native attack handling. */
public final class LeftClickerModule extends VisualModule {
    /** Shared click interval helper for both vanilla-input modules. */
    public static long intervalMs(float lo, float hi, double draw) {
        double a = Math.clamp(Math.min(lo, hi), 1f, 60f);
        double b = Math.clamp(Math.max(lo, hi), 1f, 60f);
        return Math.max(16L, Math.round(1000d / (a + (b - a) * Math.clamp(draw, 0d, 1d))));
    }
    public static long scheduleNext(long now, long interval) { return now + Math.max(1L, interval); }
    public float minCps = 9f, maxCps = 13f;
    public boolean weaponOnly = false, pauseWhileUsing = true, hitSelect = false;
    public boolean respectCooldown = true;
    public int hitSelectHurtTick = 7;
    /** Optional small camera motion after an attack, not part of hit detection. */
    public boolean cameraJitter = false;
    public float jitterYawDegrees = 0.12f;
    public float jitterPitchDegrees = 0.08f;
    public int jitterIntervalMs = 250;

    private long nextClickAtNanos;
    private long lastJitterNanos;
    private int performed;

    @Override public String id() { return "left_clicker"; }
    @Override public void clear() { nextClickAtNanos = 0L; lastJitterNanos = 0L; }
    public int performed() { return performed; }
    public static float jitterOffset(double sample, float degrees) {
        return (float) ((Math.clamp(sample, 0.0, 1.0) * 2.0 - 1.0)
            * Math.clamp(degrees, 0.0f, 0.75f));
    }

    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        var mc = MinecraftClient.getInstance();
        tickAttack(mc.isWindowFocused() &&
            GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS);
    }

    public void tickAttack(boolean attackHeld) {
        var mc = MinecraftClient.getInstance();
        if (!enabled() || mc.player == null || mc.world == null || mc.interactionManager == null ||
            mc.currentScreen != null || mc.player.isSpectator() || !attackHeld ||
            (pauseWhileUsing && (mc.options.useKey.isPressed() || mc.player.isUsingItem())) ||
            (weaponOnly && !mc.player.getMainHandStack().isIn(ItemTags.SWORDS) &&
                           !(mc.player.getMainHandStack().getItem() instanceof AxeItem))) {
            clear();
            return;
        }

        // Old Forge's default Only Entities mode never attacked blocks or empty space.
        if (!(mc.crosshairTarget instanceof EntityHitResult hit) ||
            hit.getEntity() == mc.player || !hit.getEntity().isAttackable() || !hit.getEntity().isAlive()) {
            clear();
            return;
        }
        if (hitSelect && hit.getEntity() instanceof net.minecraft.entity.LivingEntity living &&
            living.hurtTime > Math.clamp(hitSelectHurtTick, 1, 10)) return;
        if (respectCooldown && mc.player.getAttackCooldownProgress(0f) < 1.0f) return;

        // Do not overlap a manual vanilla attack or a click from the other implementation.
        if (AttackInputTracker.attackedThisTick()) return;
        long now = System.nanoTime();
        if (now < nextClickAtNanos) return;
        nextClickAtNanos = now + intervalMs(
            minCps, maxCps, ThreadLocalRandom.current().nextDouble()) * 1_000_000L;

        long interactionsBefore = AttackInputTracker.interactions();
        boolean performedAttack = ((AttackInputMixin) mc).cinder$doAttack();
        if (!performedAttack && AttackInputTracker.interactions() == interactionsBefore) return;
        performed++;
        // Visual camera variation occurs after the validated attack, never changing
        // its selected entity or bypassing Minecraft's attack constraints.
        if (cameraJitter && (lastJitterNanos == 0L ||
                now - lastJitterNanos >= Math.clamp(jitterIntervalMs, 50, 2000) * 1_000_000L)) {
            lastJitterNanos = now;
            var random = ThreadLocalRandom.current();
            mc.player.setYaw(mc.player.getYaw() + jitterOffset(random.nextDouble(), jitterYawDegrees));
            mc.player.setPitch(Math.clamp(mc.player.getPitch() + jitterOffset(random.nextDouble(), jitterPitchDegrees), -90f, 90f));
        }
    }
}
