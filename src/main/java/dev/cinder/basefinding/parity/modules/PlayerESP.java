package dev.cinder.basefinding.parity.modules;

import dev.cinder.basefinding.parity.module.Category;
import dev.cinder.basefinding.parity.module.Module;
import dev.cinder.basefinding.parity.render.Color;
import dev.cinder.basefinding.parity.render.Render3D;
import dev.cinder.basefinding.parity.render.ShapeMode;
import dev.cinder.basefinding.parity.setting.BoolSetting;
import dev.cinder.basefinding.parity.setting.ColorSetting;
import dev.cinder.basefinding.parity.setting.EnumSetting;
import dev.cinder.basefinding.parity.setting.IntSetting;
import dev.cinder.basefinding.parity.setting.Setting;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.network.PlayerListEntry;

public class PlayerESP extends Module {
   private final Setting<ShapeMode> shapeMode;
   private final Setting<Color> color;
   private final Setting<Boolean> distanceColor;
   private final Setting<Boolean> tracers;
   private final Setting<Boolean> throughWalls;
   private final Setting<Boolean> invisible;
   private final Setting<Boolean> notify;
   private final Setting<Boolean> notifyLeave;
   private final Setting<Integer> cooldown;
   private final Set<UUID> present;
   private final Map<UUID, Long> lastAlert;

   public PlayerESP() {
      super("Player ESP", "Highlights other players and notifies you when someone shows up.", Category.BASE_FINDING);
      this.group("Render");
      this.shapeMode = this.add(new EnumSetting<>("Shape Mode", "How players are drawn.", ShapeMode.Both));
      this.color = this.add(new ColorSetting("Color", "Color of the player boxes.", new Color(176, 140, 240, 255)));
      this.distanceColor = this.add(new BoolSetting("Distance Color", "Close players turn red, far ones stay in your color.", true));
      this.tracers = this.add(new BoolSetting("Tracers", "Line from your crosshair to every player.", false));
      this.throughWalls = this.add(new BoolSetting("Through Walls", "Boxes are visible through blocks.", true));
      this.invisible = this.add(new BoolSetting("Invisible Players", "Also shows players with an invisibility effect or potion.", true));
      this.group("Alerts");
      this.notify = this.add(new BoolSetting("Notify", "Notification when a player comes into render distance.", true));
      this.notifyLeave = this.add(new BoolSetting("Notify Leave", "Notification when a player leaves render distance.", false));
      this.cooldown = this.add(new IntSetting("Cooldown", "Seconds before the same player can notify again.", 30, 0, 300));
      this.present = new HashSet<>();
      this.lastAlert = new HashMap<>();
   }

   @Override
   public void onEnable() {
      this.present.clear();
      this.lastAlert.clear();
      if (mc.world != null) {
         for (PlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player) {
               this.present.add(player.getUuid());
            }
         }
      }
   }

   @Override
   public void onGameLeft() {
      this.present.clear();
      this.lastAlert.clear();
   }

   @Override public void onDisable() { this.present.clear(); this.lastAlert.clear(); }

   @Override
   public void onTick() {
      Set<UUID> now = new HashSet<>();
      long time = System.currentTimeMillis();
      this.lastAlert.entrySet().removeIf(e -> time - e.getValue() > 300_000L);

      for (PlayerEntity player : mc.world.getPlayers()) {
         if (player != mc.player) {
            UUID id = player.getUuid();
            now.add(id);
            if (!this.present.contains(id) && this.notify.get() && time - this.lastAlert.getOrDefault(id, 0L) >= this.cooldown.get().intValue() * 1000L) {
               this.lastAlert.put(id, time);
               this.info("%s spotted, %d blocks away.", player.getName().getString(), Math.round(Math.sqrt(player.squaredDistanceTo(mc.player))));
            }
         }
      }

      if (this.notifyLeave.get()) {
         for (UUID id : this.present) {
            if (!now.contains(id)) {
               PlayerListEntry entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(id);
               this.info("%s left your render distance.", entry != null ? entry.getProfile().name() : "A player");
            }
         }
      }

      this.present.clear();
      this.present.addAll(now);
   }

   @Override
   public void onRender(Render3D renderer) {
      float delta = mc.getRenderTickCounter().getTickProgress(true);
      var host = dev.cinder.basefinding.parity.compat.ParityHost.playerEsp();
      if (host == null) return;
      renderer.setDepthTest(!this.throughWalls.get());
      renderer.setLineWidth(Math.clamp(host.lineWidth, 1f, 5f));

      for (PlayerEntity player : mc.world.getPlayers()) {
         if (player != mc.player && (!player.isInvisible() || player.isGlowing() || this.invisible.get())
             && player.squaredDistanceTo(mc.player) <= Math.pow(Math.clamp(host.distance, 1, 224), 2)) {
            Vec3d offset = player.getLerpedPos(delta).subtract(player.getEntityPos());
            Box box = player.getBoundingBox().offset(offset).expand(0.05);
            Color c = Color.fromPacked(host.colorFor(player));
            if (this.distanceColor.get() && !(host.friendColorEnabled && dev.cinder.basefinding.parity.compat.ParityHost.isFriend(player))) {
               double t = Math.min(1.0, Math.sqrt(player.squaredDistanceTo(mc.player)) / 48.0);
               c = new Color(255, 70, 90, c.a()).lerp(c, t);
            }

            renderer.box(box, c.scaleAlpha(Math.clamp(host.fillOpacity,0f,1f)), c, this.shapeMode.get());
            if (this.tracers.get()) {
               Vec3d center = box.getCenter();
               renderer.tracer(center.x, center.y, center.z, c.scaleAlpha(0.8));
            }
         }
      }

      renderer.setDepthTest(false);
   }

   @Override
   public String getInfoString() {
      return this.present.isEmpty() ? null : String.valueOf(this.present.size());
   }
}
