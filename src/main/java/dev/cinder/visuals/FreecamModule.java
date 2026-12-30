package dev.cinder.visuals;

import dev.cinder.fabric.mixin.FreecamMovementInputAccessor;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.EntityPose;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.client.network.ClientPlayerEntity;

/** Direct adaptation of Anubis Freecam, 4ldenz and contributors, GPL-3.0-only. */
@Environment(EnvType.CLIENT)
public final class FreecamModule extends VisualModule {
   private static final int CHUNK_CAP = 32;
   private static final float SCROLL_STEP = 1.2F;
   public static volatile FreecamModule active;
   public static FreecamModule instance;
   // Retained Candidate 14 profile key; false reproduces donor input behavior.
   public boolean freezePlayer = false;
   private net.minecraft.client.world.ClientWorld ownerWorld;
   private ClientPlayerEntity ownerPlayer;
   private float lastSpeed = 1.0F;
   private boolean lastScrollResets = true;
   public float speed = 1.0F;
   public float verticalSpeed = 1.0F;
   public boolean smoothing = true;
   public boolean showOwnBody = true;
   public boolean showHands = true;
   public boolean bodyFollowsKeys = false;
   public boolean keepWalking = true;
   public boolean alwaysSneak = false;
   public boolean continueMovement = false;
   public boolean scrollSpeed = true;
   public boolean scrollResets = true;
   public int chunkDistance = 12;
   private Vec3d pos = Vec3d.ZERO;
   private Vec3d prev = Vec3d.ZERO;
   private float yaw;
   private float pitch;
   private boolean flyingBefore;
   private boolean cullBefore;
   private Perspective viewBefore;
   private boolean viewPushed;
   private ChunkPos focus;
   private int radius = -1;
   private boolean waiting;
   private boolean live;
   private static final PlayerInput NO_INPUT = new PlayerInput(false, false, false, false, false, false, false);
   private PlayerInput preservedInput = NO_INPUT;
   private ClientPlayerEntity capturedPlayer;
   private net.minecraft.client.world.ClientWorld capturedWorld;
   private float scrolled = 1.0F;

   public FreecamModule() { instance = this; }
   @Override public String id() { return "freecam"; }

   public boolean active() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null) return false;
      return enabled() && live && ownerWorld == mc.world && ownerPlayer == mc.player
         && ownerPlayer != null && ownerPlayer.isAlive() && mc.getCameraEntity() == mc.player;
   }
   public boolean ownsKeys() { return active(); }

   @Override protected void onEnabled() {
      MinecraftClient mc = MinecraftClient.getInstance();
      clearCapturedInput();
      // Profile restore can enable this module before a client exists.
      if (mc != null && mc.player != null && mc.world != null && mc.player.isAlive()
            && mc.currentScreen == null && mc.getOverlay() == null && mc.isWindowFocused()) {
         GameOptions keys = mc.options;
         // Anubis captures both bound keys and the current vanilla PlayerInput.
         // Take one snapshot only, before camera controls can change it.
         PlayerInput current = mc.player.input.playerInput;
         preservedInput = new PlayerInput(
            keys.forwardKey.isPressed() || current.forward(),
            keys.backKey.isPressed() || current.backward(),
            keys.leftKey.isPressed() || current.left(),
            keys.rightKey.isPressed() || current.right(),
            keys.jumpKey.isPressed() || current.jump(),
            keys.sneakKey.isPressed() || current.sneak() || mc.player.isSneaking(),
            keys.sprintKey.isPressed() || current.sprint() || mc.player.isSprinting());
         capturedPlayer = mc.player;
         capturedWorld = mc.world;
      }
   }

   private void clearCapturedInput() {
      preservedInput = NO_INPUT;
      capturedPlayer = null;
      capturedWorld = null;
   }

   private static PlayerInput normalInput(MinecraftClient mc) {
      if (mc.currentScreen != null || mc.getOverlay() != null || !mc.isWindowFocused()) return NO_INPUT;
      GameOptions keys = mc.options;
      return new PlayerInput(keys.forwardKey.isPressed(), keys.backKey.isPressed(),
         keys.leftKey.isPressed(), keys.rightKey.isPressed(), keys.jumpKey.isPressed(),
         keys.sneakKey.isPressed(), keys.sprintKey.isPressed());
   }

   private static void applyInput(ClientPlayerEntity player, PlayerInput input) {
      player.input.playerInput = input;
      float sideways = (input.left() ? 1.0F : 0.0F) - (input.right() ? 1.0F : 0.0F);
      float ahead = (input.forward() ? 1.0F : 0.0F) - (input.backward() ? 1.0F : 0.0F);
      ((FreecamMovementInputAccessor)player.input).cinder$setMoveVector(new Vec2f(sideways, ahead).normalize());
   }

   @Override public void clear() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null) {
         this.waiting = false;
         this.live = false;
         this.ownerPlayer = null;
         this.ownerWorld = null;
         clearCapturedInput();
         return;
      }
      boolean wasLive = this.live;
      boolean ownerInvalid = (wasLive && (ownerWorld != mc.world || ownerPlayer != mc.player
         || ownerPlayer == null || !ownerPlayer.isAlive() || mc.getCameraEntity() != mc.player))
         || (capturedPlayer != null && (capturedPlayer != mc.player || capturedWorld != mc.world || !capturedPlayer.isAlive()));
      this.waiting = false;
      this.live = false;
      if (active == this) {
         active = null;
      }

      clearCapturedInput();
      this.scrolled = 1.0F;
      if (this.viewPushed) {
         mc.options.setPerspective(this.viewBefore);
         this.viewPushed = false;
      }

      if (wasLive) {
         mc.chunkCullingEnabled = this.cullBefore;
         if (mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
         }

         this.releaseChunks(mc);
         if (ownerPlayer != null && ownerPlayer == mc.player && ownerWorld == mc.world) {
            ownerPlayer.getAbilities().flying = this.flyingBefore;
            // Release the input override without changing physical keybinding state.
            applyInput(ownerPlayer, ownerPlayer.isAlive() ? normalInput(mc) : NO_INPUT);
         }
      }
      this.ownerPlayer = null;
      this.ownerWorld = null;
      this.prev = this.pos = Vec3d.ZERO;
      this.yaw = this.pitch = 0.0F;
      this.waiting = enabled();
      // Never resume an old movement session in another world or on a replacement player.
      if (ownerInvalid && enabled()) setEnabled(false);
   }

   @Override public void tick(VisualContext context, VisualRenderer renderer) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (this.live && (ownerWorld != mc.world || ownerPlayer != mc.player || mc.getCameraEntity() != mc.player || !mc.player.isAlive())) {
         clear();
         return;
      }
      if (!enabled()) return;
      if (mc.player == null || mc.world == null || mc.getCameraEntity() != mc.player || !mc.player.isAlive()) return;
      if (!this.live) this.waiting = true;
      if (mc.currentScreen != null || mc.getOverlay() != null || !mc.isWindowFocused()) return;
      this.open(mc);
      ClientPlayerEntity player = mc.player;
      if (this.live && player != null) {
         this.prev = this.pos;
         if (player.getAbilities().creativeMode) {
            player.getAbilities().flying = false;
         }

         this.stepCamera(mc.options);
         this.followChunks(mc);
      }
   }

   private void open(MinecraftClient mc) {
      ClientPlayerEntity player = mc.player;
      if (this.waiting && player != null && mc.world != null) {
         if (FreelookModule.instance != null) FreelookModule.instance.clear();
         this.ownerPlayer = player;
         this.ownerWorld = mc.world;
         this.flyingBefore = player.getAbilities().flying;
         this.pos = this.prev = new Vec3d(player.getX(), player.getY() + player.getEyeHeight(EntityPose.STANDING), player.getZ());
         this.yaw = player.getYaw();
         this.pitch = player.getPitch();
         this.viewPushed = false;
         if (this.showOwnBody) {
            this.viewBefore = mc.options.getPerspective();
            if (this.viewBefore.isFirstPerson()) {
               mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
               this.viewPushed = true;
            }
         }

         this.waiting = false;
         this.live = true;
         active = this;
         if (capturedPlayer != player || capturedWorld != mc.world) clearCapturedInput();
         this.focus = null;
         this.radius = -1;
         this.cullBefore = mc.chunkCullingEnabled;
         mc.chunkCullingEnabled = false;
         this.followChunks(mc);
      }
   }

   private void stepCamera(GameOptions options) {
      double ahead = (options.forwardKey.isPressed() ? 1 : 0) - (options.backKey.isPressed() ? 1 : 0);
      double side = (options.leftKey.isPressed() ? 1 : 0) - (options.rightKey.isPressed() ? 1 : 0);
      double rise = (options.jumpKey.isPressed() ? 1 : 0) - (options.sneakKey.isPressed() ? 1 : 0);
      double step = this.flySpeed() * (this.smoothing ? 0.5 : 1.0);
      Vec3d look = Vec3d.fromPolar(0.0F, this.yaw);
      Vec3d left = new Vec3d(look.z, 0.0, -look.x);
      this.pos = this.pos
         .add(
            (look.x * ahead + left.x * side) * step,
            rise * step * this.verticalSpeed,
            (look.z * ahead + left.z * side) * step
         );
   }

   private float flySpeed() {
      refreshScrollSettings();
      return !this.scrollResets ? this.speed : MathHelper.clamp(this.speed * this.scrolled, 0.1F, 50.0F);
   }

   /** Single movement decision before vanilla consumes input. Never alter the physical keys. */
   public static void drive(MinecraftClient mc) {
      FreecamModule module = active;
      if (module != null && module.active() && mc.player != null) {
         module.pushWalk(mc);
      }
   }

   private void pushWalk(MinecraftClient mc) {
      PlayerInput source;
      // Explicit precedence: Freeze > Continue > Keep Walking > legacy live body keys.
      // Always Sneak applies independently, even when translation input is frozen.
      if (freezePlayer) {
         source = NO_INPUT;
      } else if (continueMovement) {
         source = preservedInput;
      } else if (keepWalking) {
         source = new PlayerInput(true, false, false, false, false, false, false);
      } else if (bodyFollowsKeys) {
         source = normalInput(mc);
      } else {
         source = NO_INPUT;
      }

      PlayerInput input = new PlayerInput(source.forward(), source.backward(),
         source.left(), source.right(), source.jump(),
         alwaysSneak || source.sneak(), source.sprint());
      applyInput(mc.player, input);
      // Vanilla handles sprint, sneaking, collision, gravity and movement packets.
   }

   public static String settingDescription(String key) {
      return switch (key) {
         case "speed" -> "Horizontal camera movement speed.";
         case "verticalSpeed" -> "Camera ascent and descent speed multiplier.";
         case "smoothing" -> "Smooth the detached camera movement.";
         case "showOwnBody" -> "Render your own player body from the detached camera.";
         case "showHands" -> "Render first-person hands while using Freecam.";
         case "bodyFollowsKeys" -> "Legacy: live keys also move the body if other movement modes are off.";
         case "keepWalking" -> "Walk forward only when Freeze Player and Continue Movement are off.";
         case "alwaysSneak" -> "Hold sneak independently of the selected movement mode.";
         case "continueMovement" -> "Keep directions, jump, sneak and sprint captured when enabled. Freeze Player overrides this.";
         case "freezePlayer" -> "Overrides Continue Movement and Keep Walking. Always Sneak still applies.";
         case "scrollSpeed" -> "Adjust camera speed using the mouse wheel.";
         case "scrollResets" -> "Reset temporary scroll speed when Freecam is disabled.";
         case "chunkDistance" -> "Preferred local camera chunk-cache radius.";
         default -> null;
      };
   }

   private void followChunks(MinecraftClient mc) {
      if (this.live && mc.world != null && mc.player != null) {
         ClientChunkManager cache = mc.world.getChunkManager();
         ChunkPos camera = new ChunkPos(MathHelper.floor(this.pos.x) >> 4, MathHelper.floor(this.pos.z) >> 4);
         ChunkPos feet = mc.player.getChunkPos();
         int span = Math.max(Math.abs(camera.x - feet.x), Math.abs(camera.z - feet.z));
         int preference = MathHelper.clamp(this.chunkDistance, 2, 32);
         ChunkPos next = span > preference
            ? new ChunkPos(feet.x + (camera.x - feet.x) / 2, feet.z + (camera.z - feet.z) / 2)
            : camera;
         int needed = MathHelper.clamp(Math.max(preference, span / 2 + 3), 2, 32);
         // Server center/distance packets can reset ClientChunkManager while the
         // camera focus and requested radius remain unchanged. Reassert the
         // desired camera tracking each tick; the bridge skips unchanged values.
         ((FreecamChunkTracking)cache).cinder$applyDonorTracking(next.x, next.z, needed);
         if (needed != this.radius) {
            this.radius = needed;
         }

         if (this.focus == null || next.x != this.focus.x || next.z != this.focus.z) {
            this.focus = next;
            if (mc.worldRenderer != null) {
               mc.worldRenderer.scheduleTerrainUpdate();
            }
         }
      }
   }

   private void releaseChunks(MinecraftClient mc) {
      this.focus = null;
      this.radius = -1;
      if (mc.world != null && mc.world == ownerWorld) {
         ((FreecamChunkTracking)mc.world.getChunkManager()).cinder$restoreTracking();
         if (mc.worldRenderer != null) mc.worldRenderer.scheduleTerrainUpdate();
      }
   }

   public boolean drawsSelf(Entity entity, PlayerEntity viewer) {
      MinecraftClient mc = MinecraftClient.getInstance();
      return this.showOwnBody && mc.player != null && entity == mc.player && viewer == mc.player;
   }

   public boolean keepHands() {
      return this.showHands;
   }

   public boolean showBody() {
      return this.showOwnBody;
   }

   public boolean adjustSpeed(double amount) {
      FreecamModule module = active;
      if (module != null && module.active() && module.scrollSpeed && amount != 0.0) {
         float factor = amount > 0.0 ? 1.2F : 0.8333333F;
         module.refreshScrollSettings();
         float speed = module.speed;
         if (module.scrollResets) {
            module.scrolled = MathHelper.clamp(module.scrolled * factor, 0.1F / speed, 50.0F / speed);
         } else {
            module.speed = Math.round(MathHelper.clamp(speed * factor, 0.1F, 50.0F) * 10.0F) / 10.0F;
         }

         return true;
      } else {
         return false;
      }
   }

   private void refreshScrollSettings() {
      if (lastSpeed != speed || lastScrollResets != scrollResets || !scrollSpeed) scrolled = 1.0F;
      lastSpeed = speed; lastScrollResets = scrollResets;
   }
   public Vec3d cameraPos(float delta) { return new Vec3d(getX(delta), getY(delta), getZ(delta)); }
   public float yaw() { return getYaw(); }
   public float pitch() { return getPitch(); }
   public void turn(double yRot, double xRot) {
      this.yaw += (float)yRot * 0.15F;
      this.pitch = MathHelper.clamp(this.pitch + (float)xRot * 0.15F, -90.0F, 90.0F);
   }

   public double getX(float tickDelta) {
      return MathHelper.lerp(tickDelta, this.prev.x, this.pos.x);
   }

   public double getY(float tickDelta) {
      return MathHelper.lerp(tickDelta, this.prev.y, this.pos.y);
   }

   public double getZ(float tickDelta) {
      return MathHelper.lerp(tickDelta, this.prev.z, this.pos.z);
   }

   public float getYaw() {
      return this.yaw;
   }

   public float getPitch() {
      return this.pitch;
   }
}
