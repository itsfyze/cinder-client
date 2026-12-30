package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public final class TrajectoryPreviewModule extends VisualModule {
    public boolean enderPearls = true;
    public boolean experienceBottles = true;
    public boolean fishingRods = true;
    public boolean useThemeColor = true;
    public int pathColor = 0x5CD7F5;
    public float pathOpacity = 0.85f;
    public float lineWidth = 2f;
    public boolean landingIndicator = true;
    public float maxPreviewDistance = 48f;

    private final Vec3d[] points = new Vec3d[161];
    private final VisualContext.Vec3[] vertices = new VisualContext.Vec3[points.length];
    private int count;
    private boolean hit;

    private enum Shot {
        PEARL(1.5, 0, 0.03), EXPERIENCE(0.7, -20, 0.07), FISHING(0, 0, 0.03);
        final double speed;
        final float pitchOffset;
        final double gravity;
        Shot(double speed, float pitchOffset, double gravity) {
            this.speed = speed;
            this.pitchOffset = pitchOffset;
            this.gravity = gravity;
        }
    }

    @Override public String id() { return "trajectory_preview"; }

    public void update(MinecraftClient client) {
        count = 0;
        hit = false;
        var player = client.player;
        var world = client.world;
        if (!enabled() || world == null || player == null || !player.isAlive() || player.isSpectator()
                || client.currentScreen != null || FreecamModule.instance != null && FreecamModule.instance.active()) return;

        ItemStack stack = player.getMainHandStack();
        Shot shot = shot(stack);
        if (shot == null && stack.isEmpty()) shot = shot(player.getOffHandStack());
        if (shot == null || shot == Shot.FISHING && player.fishHook != null) return;

        Vec3d position = origin(player, shot);
        Vec3d velocity = initialVelocity(player, shot);
        double traveled = 0;
        append(position);
        while (count < points.length && traveled < maxPreviewDistance) {
            if (!loaded(world, BlockPos.ofFloored(position))) break;
            if (shot != Shot.FISHING) {
                boolean wet = world.getFluidState(BlockPos.ofFloored(position)).isIn(net.minecraft.registry.tag.FluidTags.WATER);
                velocity = velocity.add(0, -shot.gravity, 0).multiply(wet ? 0.8f : 0.99f);
            }
            Vec3d movement = shot == Shot.FISHING ? velocity.add(0, -shot.gravity, 0) : velocity;
            double step = movement.length();
            if (step == 0 || !Double.isFinite(step)) break;
            if (traveled + step > maxPreviewDistance) movement = movement.multiply((maxPreviewDistance - traveled) / step);
            Vec3d next = position.add(movement);
            int startX = (int) Math.floor(position.x) >> 4;
            int startZ = (int) Math.floor(position.z) >> 4;
            int endX = (int) Math.floor(next.x) >> 4;
            int endZ = (int) Math.floor(next.z) >> 4;
            if (!world.getChunkManager().isChunkLoaded(endX, endZ)
                    || (startX != endX && startZ != endZ && (!world.getChunkManager().isChunkLoaded(startX, endZ)
                    || !world.getChunkManager().isChunkLoaded(endX, startZ)))) break;
            var ray = world.raycast(new RaycastContext(position, next, RaycastContext.ShapeType.COLLIDER,
                    shot == Shot.FISHING ? RaycastContext.FluidHandling.WATER : RaycastContext.FluidHandling.NONE, player));
            if (ray.getType() == HitResult.Type.BLOCK) {
                if (!loaded(world, ray.getBlockPos())) break;
                append(ray.getPos());
                hit = true;
                return;
            }
            if (next.y < world.getBottomY()) break;
            append(next);
            traveled += step;
            position = next;
            if (shot == Shot.FISHING) velocity = movement.multiply(0.92);
        }
    }

    private void append(Vec3d position) {
        points[count] = position;
        vertices[count++] = new VisualContext.Vec3(position.x, position.y, position.z);
    }

    private static boolean loaded(net.minecraft.client.world.ClientWorld world, BlockPos position) {
        return world.getChunkManager().isChunkLoaded(position.getX() >> 4, position.getZ() >> 4);
    }

    private Shot shot(ItemStack stack) {
        if (enderPearls && stack.isOf(Items.ENDER_PEARL)) return Shot.PEARL;
        if (experienceBottles && stack.isOf(Items.EXPERIENCE_BOTTLE)) return Shot.EXPERIENCE;
        if (fishingRods && stack.isOf(Items.FISHING_ROD)) return Shot.FISHING;
        return null;
    }

    private static Vec3d origin(ClientPlayerEntity player, Shot shot) {
        if (shot != Shot.FISHING) return player.getEyePos().add(0, -0.1, 0);
        double yaw = Math.toRadians(player.getYaw());
        return player.getEyePos().add(-Math.sin(yaw) * 0.3, 0, Math.cos(yaw) * 0.3);
    }

    private static Vec3d initialVelocity(ClientPlayerEntity player, Shot shot) {
        if (shot == Shot.FISHING) {
            double yaw = Math.toRadians(player.getYaw());
            double slope = Math.clamp(-Math.tan(Math.toRadians(player.getPitch())), -5.0, 5.0);
            Vec3d direction = new Vec3d(-Math.sin(yaw), slope, Math.cos(yaw));
            return direction.multiply(0.6 / direction.length() + 0.5);
        }
        var motion = player.getVelocity();
        double yaw = Math.toRadians(player.getYaw());
        double pitch = Math.toRadians(player.getPitch());
        double offsetPitch = Math.toRadians(player.getPitch() + shot.pitchOffset);
        Vec3d direction = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(offsetPitch),
                Math.cos(yaw) * Math.cos(pitch));
        return direction.normalize().multiply(shot.speed)
                .add(motion.x, player.isOnGround() ? 0 : motion.y, motion.z);
    }

    @Override public void frame(VisualContext context, VisualRenderer renderer) {
        int rgb = (useThemeColor ? dev.cinder.fabric.ui.CinderTheme.readable() : pathColor) | 0xFF000000;
        VisualContext.Vec3 previous = null;
        for (int index = 0; index < count; index++) {
            var next = vertices[index];
            if (previous != null) renderer.line(previous, next, lineWidth / 60f, rgb, pathOpacity);
            previous = next;
        }
        if (hit && landingIndicator && previous != null) {
            renderer.line(previous.add(-0.18, 0.02, 0), previous.add(0.18, 0.02, 0), lineWidth / 60f, rgb, pathOpacity);
            renderer.line(previous.add(0, 0.02, -0.18), previous.add(0, 0.02, 0.18), lineWidth / 60f, rgb, pathOpacity);
        }
    }

    @Override public void clear() { count = 0; hit = false; }
}
