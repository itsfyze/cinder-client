/* Bounding-box interpolation adapted from Meteor Client, GPL-3.0, Copyright Meteor Development; commit 48030717dc0d4898a195a713fb048bf597fc5b54. */
package dev.cinder.visuals;
import dev.cinder.visuals.VisualContext.Kind;
import dev.cinder.visuals.VisualContext.Vec3;
import java.util.UUID;
import net.minecraft.entity.player.PlayerEntity;

/** Player wireframe boxes using Cinder's existing world-line renderer. */
public final class PlayerEspModule extends VisualModule {
    public enum Mode { BOX, WIREFRAME, TWO_D, GLOW, SHADER; public String toString() { return this == TWO_D ? "2D" : this == WIREFRAME ? "Wireframe" : this == GLOW ? "Glow" : this == SHADER ? "Shader" : "Box"; } }
    public Mode mode = Mode.BOX;
    public enum ShapeMode { LINES, SIDES, BOTH }
    public ShapeMode shapeMode = ShapeMode.BOTH;
    public float fillOpacity = 0.3f;
    public int outlineWidth = 2;
    public float glowMultiplier = 3.5f;
    public float distance = 128f;
    public float lineWidth = 1f;
    public int color = 0xFFB08CF0;
    public boolean friendColorEnabled = true;
    public int friendColor = 0x00FF00;
    private CinderFriends friends;

    public void setFriends(CinderFriends friends) {
        this.friends = friends;
    }

    public int colorFor(PlayerEntity player) {
        return colorFor(player.getUuid(), player.getGameProfile().name());
    }

    public int colorFor(UUID uuid, String profileName) {
        return friendColorEnabled && friends != null && friends.contains(uuid, profileName)
                ? 0xFF000000 | friendColor : color;
    }

    // SoberClient PlayerESP settings and arrival/departure tracking.
    public boolean distanceColor = true;
    public boolean tracers = false;
    public boolean invisible = true;
    public boolean notify = true;
    public boolean notifyLeave = false;
    public int cooldown = 30;
    private final java.util.Set<UUID> present = new java.util.HashSet<>();
    private final java.util.Map<UUID, Long> lastAlert = new java.util.HashMap<>();
    private boolean initialized;
    public boolean throughWalls = true;
    public boolean showName = false;
    public boolean showHealth = false;
    @Override public String id() { return "player_esp"; }
    @Override public void clear() {
        present.clear();
        lastAlert.clear();
        initialized = false;
    }

    public void update(net.minecraft.client.MinecraftClient client) {
        if (!enabled() || client.world == null || client.player == null) return;
        if (!initialized) {
            for (PlayerEntity player : client.world.getPlayers())
                if (player != client.player) present.add(player.getUuid());
            initialized = true;
            return;
        }
        java.util.Set<UUID> now = new java.util.HashSet<>();
        long time = System.currentTimeMillis();
        for (PlayerEntity player : client.world.getPlayers()) {
            if (player == client.player) continue;
            UUID id = player.getUuid();
            now.add(id);
            if (!present.contains(id) && notify && time - lastAlert.getOrDefault(id, 0L) >= Math.clamp(cooldown, 0, 300) * 1000L) {
                lastAlert.put(id, time);
                dev.cinder.fabric.ui.CinderNotifications.push("Player ESP",
                    player.getName().getString() + " spotted, " + Math.round(Math.sqrt(player.squaredDistanceTo(client.player))) + " blocks away.",
                    dev.cinder.fabric.ui.CinderNotifications.Type.INFO);
            }
        }
        if (notifyLeave) {
            for (UUID id : present) {
                if (!now.contains(id)) {
                    var entry = client.getNetworkHandler() == null ? null : client.getNetworkHandler().getPlayerListEntry(id);
                    dev.cinder.fabric.ui.CinderNotifications.push("Player ESP",
                        (entry != null ? entry.getProfile().name() : "A player") + " left your render distance.",
                        dev.cinder.fabric.ui.CinderNotifications.Type.INFO);
                }
            }
        }
        present.clear();
        present.addAll(now);
    }

    public void renderOriginal(dev.cinder.basefinding.render.Render3D renderer, float delta) {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        if (client.world == null || client.player == null || mode != Mode.BOX) return;
        renderer.setDepthTest(!throughWalls);
        try {
            for (PlayerEntity player : client.world.getPlayers()) {
                if (player == client.player || (player.isInvisible() && !player.isGlowing() && !invisible)
                        || player.squaredDistanceTo(client.player) > Math.pow(Math.clamp(distance, 1, 224), 2)) continue;
                var offset = player.getLerpedPos(delta).subtract(player.getEntityPos());
                var box = player.getBoundingBox().offset(offset).expand(0.05);
                var c = dev.cinder.basefinding.render.Color.fromPacked(colorFor(player));
                if (distanceColor && !(friendColorEnabled && friends != null && friends.contains(player.getUuid(), player.getGameProfile().name()))) {
                    double t = Math.min(1.0, Math.sqrt(player.squaredDistanceTo(client.player)) / 48.0);
                    c = new dev.cinder.basefinding.render.Color(255, 70, 90, c.a()).lerp(c, t);
                }
                var shape = switch (shapeMode) {
                    case LINES -> dev.cinder.basefinding.render.ShapeMode.Lines;
                    case SIDES -> dev.cinder.basefinding.render.ShapeMode.Sides;
                    case BOTH -> dev.cinder.basefinding.render.ShapeMode.Both;
                };
                renderer.setLineWidth(Math.clamp(lineWidth, 1, 5));
                renderer.box(box, c.scaleAlpha(Math.clamp(fillOpacity, 0f, 1f)), c, shape);
                if (tracers) {
                    var center = box.getCenter();
                    renderer.tracer(center.x, center.y, center.z, c.scaleAlpha(0.8));
                }
            }
        } finally {
            renderer.setDepthTest(false);
            renderer.setLineWidth(2f);
        }
    }
    @Override public void frame(VisualContext context, VisualRenderer renderer) {
        if (mode == Mode.TWO_D || mode == Mode.GLOW || mode == Mode.SHADER || context.entities() == null) return;
        int count=0;
        for (var entity: context.entities()) {
            if (entity.kind()!=Kind.PLAYER || entity.position()==null || entity.position().distanceSq(context.camera()) > Math.pow(Math.clamp(distance,1,224),2)) continue;
            var p=entity.position();
            var world=net.minecraft.client.MinecraftClient.getInstance().world;
            var target=world == null ? null : world.getEntityById(entity.id());
            if (!(target instanceof PlayerEntity player)) continue;
            if (player.isInvisible() && !player.isGlowing() && !invisible) continue;
            if (mode == Mode.WIREFRAME) {
                dev.cinder.fabric.effects.EspModelCapture.draw(player, p, context.partialTick(), this, renderer);
                if (++count >= 100) break;
                continue;
            }
            // Interpolation relative to actual bounds, adapted from Meteor ESP Box mode.
            int espColor = colorFor(player);
            var box=target.getBoundingBox();
            double ox=p.x()-target.getX(), oy=p.y()-target.getY(), oz=p.z()-target.getZ();
            double height=box.maxY-box.minY;
            Vec3 a=new Vec3(box.minX+ox,box.minY+oy,box.minZ+oz), b=new Vec3(box.maxX+ox,box.minY+oy,box.minZ+oz), c=new Vec3(box.maxX+ox,box.minY+oy,box.maxZ+oz), d=new Vec3(box.minX+ox,box.minY+oy,box.maxZ+oz);
            Vec3 A=a.add(0,height,0), B=b.add(0,height,0), C=c.add(0,height,0), D=d.add(0,height,0);
            float width=Math.clamp(lineWidth,1,5)*.018f;
            if (mode != Mode.BOX && shapeMode != ShapeMode.LINES) renderer.boxSides(a,C,espColor,Math.clamp(fillOpacity,0f,1f),throughWalls);
            if (mode != Mode.BOX && shapeMode != ShapeMode.SIDES) {
            renderer.lineDepth(a,b,width,espColor,1,throughWalls); renderer.lineDepth(b,c,width,espColor,1,throughWalls); renderer.lineDepth(c,d,width,espColor,1,throughWalls); renderer.lineDepth(d,a,width,espColor,1,throughWalls);
            renderer.lineDepth(A,B,width,espColor,1,throughWalls); renderer.lineDepth(B,C,width,espColor,1,throughWalls); renderer.lineDepth(C,D,width,espColor,1,throughWalls); renderer.lineDepth(D,A,width,espColor,1,throughWalls);
            renderer.lineDepth(a,A,width,espColor,1,throughWalls); renderer.lineDepth(b,B,width,espColor,1,throughWalls); renderer.lineDepth(c,C,width,espColor,1,throughWalls); renderer.lineDepth(d,D,width,espColor,1,throughWalls);
            }
            if (showName || showHealth) {
                String name=showName && entity.displayName()!=null ? entity.displayName() : "";
                String hp=showHealth ? String.format(java.util.Locale.ROOT," %.1f HP",entity.health()) : "";
                renderer.label(p.add(0,height+0.25,0),name+hp,1f,color,true);
            }
            if (++count>=100) break;
        }
    }
}


