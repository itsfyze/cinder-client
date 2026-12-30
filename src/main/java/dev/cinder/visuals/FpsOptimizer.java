package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.particle.ParticlesMode;

public final class FpsOptimizer extends VisualModule {
    public boolean optimizeClient = true;
    public boolean frustumCulling = true;
    public boolean optimizeEffects = false;
    public boolean lowEndMode = false;
    public float scanBudgetMs = 2f;

    private boolean applied;
    private final dev.cinder.fabric.effects.GraphicsOptionOwnership optionsOwner =
        new dev.cinder.fabric.effects.GraphicsOptionOwnership("FPS Optimizer");

    public void optionWritten(net.minecraft.client.option.SimpleOption<?> option) { optionsOwner.optionWritten(option); }
    private int nextScan;

    @Override public String id() { return "fps_optimizer"; }

    public boolean optimizing() { return enabled() && optimizeClient; }
    public boolean culling() { return optimizing() && frustumCulling; }

    public void updateOptions(MinecraftClient client) {
        if (!enabled() || !lowEndMode) {
            restore(client.options);
            return;
        }
        if (applied) return;
        if (!optionsOwner.restore()) return;
        var options = client.options;
        applied = true;
        try {
            optionsOwner.force(options.getCloudRenderMode(), CloudRenderMode.OFF);
            optionsOwner.force(options.getParticles(), ParticlesMode.MINIMAL);
            optionsOwner.force(options.getEntityShadows(), false);
            optionsOwner.force(options.getAo(), false);
            optionsOwner.force(options.getBiomeBlendRadius(), 0);
            optionsOwner.force(options.getEntityDistanceScaling(), Math.min(.75, options.getEntityDistanceScaling().getValue()));
        } catch (RuntimeException failure) {
            optionsOwner.restore();
            dev.cinder.fabric.CinderLog.warn("fps", "Could not apply all Low End Mode options", failure);
        }
    }

    public void restore(GameOptions options) {
        optionsOwner.restore();
        applied = false;
    }

    public void scan(MinecraftClient client, ScanTask[] tasks) {
        if (!optimizing()) {
            for (var task : tasks) task.run(client, Long.MAX_VALUE);
            nextScan = 0;
            return;
        }
        long started = System.nanoTime();
        long limit = (long)(Math.clamp(scanBudgetMs, .5f, 8f) * 1_000_000);
        long deadline = started + limit;
        for (int i = 0; i < tasks.length; i++) {
            tasks[nextScan].run(client, deadline);
            nextScan = (nextScan + 1) % tasks.length;
            if (System.nanoTime() - started >= limit) break;
        }
    }

    @Override public void clear() { nextScan = 0; }

    @FunctionalInterface
    public interface ScanTask {
        void run(MinecraftClient client, long deadline);
    }

}
