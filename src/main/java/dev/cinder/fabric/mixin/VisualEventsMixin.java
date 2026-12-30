package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import dev.cinder.visuals.ActivityDetectors.MotionScanner.Reason;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.item.Items;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.sound.SoundEvents;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.world.WorldEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
abstract class VisualEventsMixin {
    @WrapMethod(method = "onPlayerPositionLook")
    private void cinder$localTeleport(PlayerPositionLookS2CPacket packet, Operation<Void> original) {
        var client = MinecraftClient.getInstance();
        var player = client.isOnThread() ? client.player : null;
        var before = player == null ? null : player.getEntityPos();
        original.call(packet);
        if (before != null && player == client.player &&
                !packet.relatives().contains(PositionFlag.X) &&
                !packet.relatives().contains(PositionFlag.Y) &&
                !packet.relatives().contains(PositionFlag.Z)) {
            boolean pearlCompatible = packet.relatives().containsAll(PositionFlag.ROT) &&
                    packet.relatives().containsAll(PositionFlag.DELTA);
            FabricVisualRuntime.localTeleport(player, before, pearlCompatible);
        }
    }

    @WrapMethod(method = "onPlayerRespawn")
    private void cinder$dimension(PlayerRespawnS2CPacket packet, Operation<Void> original) {
        var client = MinecraftClient.getInstance();
        var before = client.isOnThread() ? client.world : null;
        original.call(packet);
        if (before != null) FabricVisualRuntime.dimensionChanged(before, client.world);
    }

    @Inject(method = "onEntitiesDestroy", at = @At("HEAD"))
    private void cinder$removedPearl(EntitiesDestroyS2CPacket packet, CallbackInfo ci) {
        var client = MinecraftClient.getInstance();
        if (!client.isOnThread() || client.world == null) return;
        for (int id : packet.getEntityIds()) {
            if (client.world.getEntityById(id) instanceof EnderPearlEntity pearl) FabricVisualRuntime.pearlRemoved(pearl);
        }
    }

    @Inject(method = "onExplosion", at = @At("TAIL"))
    private void cinder$explosionEffect(ExplosionS2CPacket packet, CallbackInfo ci) {
        FabricVisualRuntime.explosion(packet.center());
        if (packet.explosionSound().equals(SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST) ||
                packet.explosionSound().equals(SoundEvents.ENTITY_BREEZE_WIND_BURST)) {
            FabricVisualRuntime.windBurst(packet.center());
        }
    }

    @Inject(method = "onEntityDamage", at = @At("TAIL"))
    private void cinder$arrowEntityImpact(EntityDamageS2CPacket packet, CallbackInfo ci) {
        FabricVisualRuntime.arrowEntityImpact(packet.sourceDirectId(), packet.entityId());
    }

    @Inject(method = "onWorldEvent", at = @At("TAIL"))
    private void cinder$experienceBottleImpact(WorldEventS2CPacket packet, CallbackInfo ci) {
        // Experience bottles use the normal splash event with their fixed particle color.
        if (!packet.isGlobal() && packet.getEventId() == WorldEvents.SPLASH_POTION_SPLASHED &&
                packet.getData() == -13083194) {
            FabricVisualRuntime.experienceBottleSplash(packet.getPos());
        }
    }

    @Inject(method = "onEntityStatus", at = @At("TAIL"))
    private void cinder$totemEffect(EntityStatusS2CPacket packet, CallbackInfo ci) {
        var world = MinecraftClient.getInstance().world;
        if (world == null) return;
        if (packet.getStatus() == EntityStatuses.USE_TOTEM_OF_UNDYING) {
            FabricVisualRuntime.totem(packet.getEntity(world));
        } else if (packet.getStatus() == EntityStatuses.PLAY_DEATH_SOUND_OR_ADD_PROJECTILE_HIT_PARTICLES) {
            var entity = packet.getEntity(world);
            FabricVisualRuntime.entityDeath(entity);
            FabricVisualRuntime.projectileImpact(entity);
        } else if (packet.getStatus() == EntityStatuses.EXPLODE_FIREWORK_CLIENT) {
            FabricVisualRuntime.projectileImpact(packet.getEntity(world));
        }
    }
    @Inject(method = "onEntityStatus", at = @At("HEAD"))
    private void cinder$brokenShield(EntityStatusS2CPacket packet, CallbackInfo ci) {
        var client = MinecraftClient.getInstance();
        if (!client.isOnThread() || client.world == null ||
                (packet.getStatus() != EntityStatuses.BREAK_MAINHAND &&
                        packet.getStatus() != EntityStatuses.BREAK_OFFHAND)) return;
        if (packet.getEntity(client.world) instanceof PlayerEntity player) {
            var equipped = packet.getStatus() == EntityStatuses.BREAK_MAINHAND
                    ? player.getMainHandStack() : player.getOffHandStack();
            if (equipped.isOf(Items.SHIELD)) FabricVisualRuntime.shield(player.getId(), true);
        }
    }

    @Inject(method = "onEntitySpawn", at = @At("TAIL"))
    private void cinder$motionSpawn(net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket packet, CallbackInfo ci) {
        var scanner = FabricVisualRuntime.motionScanner();
        var client = MinecraftClient.getInstance();
        if (scanner == null || !scanner.enabled() || !scanner.entities || client.world == null) return;
        var entity = client.world.getEntityById(packet.getEntityId());
        if (entity == null) return;
        Reason reason = switch (entity) {
            case net.minecraft.entity.ItemEntity ignored -> Reason.ITEM;
            case net.minecraft.entity.ExperienceOrbEntity ignored -> Reason.ITEM;
            case net.minecraft.entity.vehicle.AbstractMinecartEntity ignored -> Reason.VEHICLE;
            case net.minecraft.entity.TntEntity ignored -> Reason.VEHICLE;
            default -> null;
        };
        if (reason != null) scanner.record(client, packet.getX(), packet.getY(), packet.getZ(), reason);
    }

    @Inject(method = "onBlockEvent", at = @At("TAIL"))
    private void cinder$motionBlockEvent(net.minecraft.network.packet.s2c.play.BlockEventS2CPacket packet, CallbackInfo ci) {
        var scanner = FabricVisualRuntime.motionScanner();
        if (scanner == null || !scanner.enabled()) return;
        var client = MinecraftClient.getInstance();
        if (scanner.containers && packet.getType() == 1 && packet.getData() > 0
                && (packet.getBlock() instanceof net.minecraft.block.ChestBlock
                || packet.getBlock() instanceof net.minecraft.block.EnderChestBlock
                || packet.getBlock() instanceof net.minecraft.block.ShulkerBoxBlock)) {
            scanner.record(client, packet.getPos(), Reason.CONTAINER);
        } else if (scanner.redstone && packet.getBlock() instanceof net.minecraft.block.PistonBlock) {
            scanner.record(client, packet.getPos(), Reason.REDSTONE);
        }
    }

    @Inject(method = "onChunkData", at = @At("TAIL"))
    private void cinder$activityChunk(net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket packet, CallbackInfo ci) {
        var inspector = FabricVisualRuntime.activityInspector();
        if (inspector != null) inspector.chunkLoaded(packet.getChunkX(), packet.getChunkZ());
        FabricVisualRuntime.prioritizeBaseFinderChunk(packet.getChunkX(), packet.getChunkZ(), true);
    }

    @Inject(method = "onLightUpdate", at = @At("TAIL"))
    private void cinder$activityLight(net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket packet, CallbackInfo ci) {
        var inspector = FabricVisualRuntime.activityInspector();
        if (inspector != null) inspector.observeLight(MinecraftClient.getInstance(), packet);
    }

    @Inject(method = "onPlaySound", at = @At("TAIL"))
    private void cinder$positionalShield(PlaySoundS2CPacket packet, CallbackInfo ci) {
        var scanner = FabricVisualRuntime.motionScanner();
        if (scanner != null && scanner.enabled() && scanner.sounds && packet.getCategory() == net.minecraft.sound.SoundCategory.BLOCKS)
            scanner.record(MinecraftClient.getInstance(), packet.getX(), packet.getY(), packet.getZ(), Reason.SOUND);
        if (packet.getSound().equals(SoundEvents.ITEM_SHIELD_BLOCK) ||
                packet.getSound().equals(SoundEvents.ITEM_SHIELD_BREAK)) {
            FabricVisualRuntime.shieldAt(new Vec3d(packet.getX(), packet.getY(), packet.getZ()),
                    packet.getSound().equals(SoundEvents.ITEM_SHIELD_BREAK));
        }
    }

    @Inject(method = "onPlaySoundFromEntity", at = @At("TAIL"))
    private void cinder$shieldEffect(PlaySoundFromEntityS2CPacket packet, CallbackInfo ci) {
        if (packet.getSound().equals(SoundEvents.ITEM_SHIELD_BLOCK)) {
            FabricVisualRuntime.shield(packet.getEntityId(), false);
        } else if (packet.getSound().equals(SoundEvents.ITEM_SHIELD_BREAK)) {
            FabricVisualRuntime.shield(packet.getEntityId(), true);
        }
    }

    @Inject(method = "onItemPickupAnimation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientWorld;getEntityById(I)Lnet/minecraft/entity/Entity;", ordinal = 0))
    private void cinder$itemPickup(ItemPickupAnimationS2CPacket packet, CallbackInfo ci) {
        FabricVisualRuntime.pickup(packet.getEntityId(), packet.getCollectorEntityId());
    }
}
