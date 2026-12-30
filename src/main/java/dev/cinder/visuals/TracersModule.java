package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import java.util.ArrayList;
import java.util.List;

/** A modern Fabric world-rendered port of the Forge Tracers effect. */
public final class TracersModule extends VisualModule {
    public enum Origin { CENTER, BELOW }
    public Origin origin = Origin.CENTER;
    public boolean throughWalls = true;
    public float lineWidth = 1f;
    public float distance = 256f;
    public int color = 2144193997;
    public boolean rainbow = false;
    public boolean redshiftWithDistance = false;
    public enum Style { Lines, Offscreen }
    public enum Target { Head, Body, Feet }
    public Style style = Style.Lines;
    public Target target = Target.Body;
    public boolean players = true, animals = false, waterAnimals = false, monsters = false, ambient = false, misc = false;
    public boolean ignoreSelf = false, ignoreFriends = false, showInvisible = true, stem = true;
    public boolean distanceColors = false, friendOverride = true, teamColors = true;
    public float distanceOffscreen = 200, sizeOffscreen = 10, blinkOffscreenSpeed = 4;
    public boolean blinkOffscreen = true;
    public int friendColor = -16711756, animalsColor = 2140274577, waterAnimalsColor = 2140246527,
            monstersColor = 2147455377, ambientColor = 2135640907, miscColor = 2140246417;
    private CinderFriends friends;
    public void setFriends(CinderFriends value) { friends = value; }
    private boolean isFriend(Entity entity) {
        return entity instanceof PlayerEntity p && friends != null && friends.contains(p.getUuid(), p.getGameProfile().name());
    }

    private Integer groupColor(Entity entity) {
        if (entity instanceof PlayerEntity) return players ? color : null;
        return switch (entity.getType().getSpawnGroup().name()) {
            case "CREATURE" -> animals ? animalsColor : null;
            case "WATER_CREATURE", "WATER_AMBIENT", "UNDERGROUND_WATER_CREATURE", "AXOLOTLS" -> waterAnimals ? waterAnimalsColor : null;
            case "MONSTER" -> monsters ? monstersColor : null;
            case "AMBIENT" -> ambient ? ambientColor : null;
            default -> misc ? miscColor : null;
        };
    }

    public List<Entity> targets(MinecraftClient mc) {
        if (mc.world == null || mc.player == null) return List.of();
        boolean skipSelf = ignoreSelf || mc.getCameraEntity() == mc.player;
        double maxSq = distance * (double)distance;
        var eye = mc.gameRenderer.getCamera().getCameraPos();
        double view = (mc.options.getClampedViewDistance() + 1) * 16.0;
        List<Entity> result = new ArrayList<>();
        for (Entity entity : mc.world.getEntities()) {
            if ((entity != mc.player || !skipSelf) && groupColor(entity) != null
                    && entity.squaredDistanceTo(mc.player) <= maxSq && (!ignoreFriends || !isFriend(entity))
                    && (showInvisible || !entity.isInvisible()) && Math.abs(eye.x - entity.getX()) < view
                    && Math.abs(eye.z - entity.getZ()) < view) result.add(entity);
        }
        return result;
    }

    public int colorOf(MinecraftClient mc, Entity entity, long now) {
        boolean friend = isFriend(entity);
        if (rainbow) return 0xFF000000 | java.awt.Color.HSBtoRGB((now % 6000) / 6000f, .9f, 1f);
        if (distanceColors || redshiftWithDistance) {
            if (friend && friendOverride) return friendColor;
            var eye = mc.gameRenderer.getCamera().getCameraPos();
            double percent = Math.sqrt(eye.squaredDistanceTo(entity.getX(), entity.getY(), entity.getZ())) / 60.0;
            if (percent > 1.0) return -16711936;
            int r = percent < .5 ? 255 : 255 - (int)(255 * (percent - .5) / .5);
            int g = percent < .5 ? (int)(255 * percent / .5) : 255;
            return 0xFF000000 | r << 16 | g << 8;
        }
        int base = groupColor(entity);
        if (entity instanceof PlayerEntity p) {
            if (friend) return (base & 0xFF000000) | (friendColor & 0xFFFFFF);
            int team = teamColors ? teamColor(p) : 0xFFFFFF;
            if (team != 0xFFFFFF) return (base & 0xFF000000) | team;
        }
        return base;
    }

    private static int teamColor(PlayerEntity player) {
        var counts = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
        var name = player.getDisplayName();
        if (name == null) return 0xFFFFFF;
        name.visit((segment, text) -> {
            var c = segment.getColor();
            counts.addTo(c == null ? 0xFFFFFF : c.getRgb(), text.length());
            return java.util.Optional.empty();
        }, net.minecraft.text.Style.EMPTY);
        int best = 0xFFFFFF, bestCount = 0;
        for (var entry : counts.int2IntEntrySet()) {
            if (entry.getIntValue() > bestCount) {
                best = entry.getIntKey();
                bestCount = entry.getIntValue();
            }
        }
        return best;
    }

    public float blinkAlpha(long now) {
        double time = now * (blinkOffscreenSpeed / 4.0);
        return (float)Math.abs(time % 1000.0 - 500.0) / 500f;
    }

    @Override public String id() { return "tracers"; }
    public void renderOriginal(dev.cinder.basefinding.render.Render3D renderer, float partialTick) {
        var mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden || style != Style.Lines) return;
        var start = dev.cinder.fabric.effects.EspScreenRenderer.tracerOrigin(mc.world);
        if (start == null) return;
        if (origin == Origin.BELOW) start = start.add(0,-.12,0);
        renderer.setDepthTest(!throughWalls);
        renderer.setLineWidth(Math.clamp(lineWidth, 1, 5));
        long now = System.currentTimeMillis();
        for (var entity : targets(mc)) {
            var feet = entity.getLerpedPos(partialTick);
            double height = entity.getBoundingBox().getLengthY();
            double up = switch (target) { case Head -> height; case Body -> height / 2; default -> 0; };
            var color = dev.cinder.basefinding.render.Color.fromPacked(colorOf(mc, entity, now));
            renderer.line(start.x,start.y,start.z,feet.x,feet.y+up,feet.z,color);
            if (stem) renderer.line(feet.x,feet.y,feet.z,feet.x,feet.y+height,feet.z,color);
        }
    }
}