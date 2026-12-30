package dev.cinder.fabric.effects;

import dev.cinder.visuals.ElytraFlyModule;
import dev.cinder.visuals.ElytraFlyModule.Mode;
import dev.cinder.visuals.ElytraFlyModule.Rules;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.UUID;
import java.util.function.Predicate;

public final class LocalElytraRuntime {
    private static volatile Request request;
    private static volatile Rotation rotation;
    private static volatile boolean enabled;
    private static final Flight SERVER = new Flight();
    private static final Flight CLIENT = new Flight();

    private LocalElytraRuntime() {}

    public static void register(ElytraFlyModule module) {
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            enabled = module.enabled();
            var server = client.getServer();
            var player = client.player;
            if (!enabled || player == null || !eligible(player)
                    || client.getOverlay() != null || !client.isWindowFocused()) {
                request = null;
                if (CLIENT.owner != null) CLIENT.clear();
                return;
            }
            if(server!=null && server.isRemote()) server=null;
            var active = new Request(server, player.getEntityWorld().getRegistryKey(), player.getUuid(), module.rules(),
                    client.options.jumpKey.isPressed());
            request = active;
            if(server==null) {
                rotation=null;
                CLIENT.bind(player,active.rules().mode());
                remoteSteer(player,active.rules());
                return;
            }
            var facing = rotation;
            if (player.isGliding() && facing != null && facing.server() == server && facing.dimension() == active.dimension()
                    && facing.player().equals(active.player()) && facing.mode() == active.rules().mode()) {
                player.setPitch(facing.pitch());
                player.setYaw(facing.yaw());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            request = null;
            rotation = null;
            CLIENT.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server instanceof IntegratedServer integrated) update(integrated);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (server instanceof IntegratedServer && SERVER.owner != null
                    && SERVER.owner.getEntityWorld().getServer() == server) {
                SERVER.clear();
                rotation = null;
            }
        });
    }

    private static void remoteSteer(ClientPlayerEntity player,Rules rules) {
        // Normal local view updates only; vanilla controls gliding, collision and the outgoing movement stream.
        if(rules.mode()==Mode.Pitch40 && player.isGliding() && hasElytra(player)) {
            if(!CLIENT.pitchStarted && player.getY()>=rules.upperBound() && player.getY()-40>=rules.lowerBound()) CLIENT.pitchStarted=true;
            if(!CLIENT.pitchStarted)return;
            if(CLIENT.pitchingDown && player.getY()<=rules.lowerBound())CLIENT.pitchingDown=false;
            else if(!CLIENT.pitchingDown && player.getY()>=rules.upperBound())CLIENT.pitchingDown=true;
            if(!CLIENT.pitchingDown){
                CLIENT.pitch-=rules.rotateUp()+player.getRandom().nextFloat()-.5f;
                if(CLIENT.pitch < -54.77f){CLIENT.pitch=-54.77f;CLIENT.pitchingDown=true;}
            } else if(CLIENT.pitch<37.72f)CLIENT.pitch+=rules.rotateDown()+.5f*(player.getRandom().nextFloat()-.5f);
            player.setPitch(CLIENT.pitch);
        } else if(rules.mode()==Mode.Bounce && hasElytra(player) && !player.isClimbing() && !player.isTouchingWater()) {
            if(rules.autoJump() && player.isOnGround())player.jump();
            if(player.isGliding()){
                float yaw=switch(rules.yawLock()){
                    case Smart -> Math.round((player.getYaw()+1)/45)*45;
                    case Simple -> rules.yaw();
                    case None -> player.getYaw();
                };
                player.setYaw(yaw);
                if(rules.pitchLock())player.setPitch(rules.pitch());
            }
        }
    }

    private static boolean eligible(PlayerEntity player) {
        return player.isAlive() && !player.isSpectator() && !player.hasVehicle() && !player.getAbilities().flying;
    }

    private static Request request(PlayerEntity player) {
        var active = request;
        if(active==null || !eligible(player) || active.dimension()!=player.getEntityWorld().getRegistryKey()
                || !active.player().equals(player.getUuid()))return null;
        if(player instanceof ServerPlayerEntity host)
            return active.server()!=null && !active.server().isRemote() && active.server().isOnThread()
                && host.getEntityWorld().getServer()==active.server() && active.server().isHost(host.getPlayerConfigEntry()) ? active:null;
        var client=MinecraftClient.getInstance();
        return player==client.player && client.isOnThread() ? active:null;
    }

    private static void update(IntegratedServer server) {
        var profile = server.getHostProfile();
        var host = profile == null ? null : server.getPlayerManager().getPlayer(profile.id());
        var active = host == null ? null : request(host);
        rotation = null;
        if (active == null || active.server() != server) {
            if (SERVER.owner == null) return;
            if (host == null || host != SERVER.owner || server.isRemote() || !host.isAlive() || host.isRemoved()) {
                SERVER.clear();
            } else if (!enabled) {
                if (SERVER.swap == ElytraFlyModule.ChestSwap.WaitForGround && !host.isOnGround()
                        && SERVER.returnSlot >= 0) return;
                if (SERVER.swap != ElytraFlyModule.ChestSwap.Never) restoreChest(host);
                SERVER.clear();
            } else {
                // A menu or temporary loss of focus suspends control, not equipment ownership.
                SERVER.resetMotion();
            }
            return;
        }
        var rules = active.rules();
        SERVER.bind(host, rules.mode());
        if (!SERVER.activated) {
            SERVER.activated = true;
            if (rules.chestSwap() != ElytraFlyModule.ChestSwap.Never
                    && !host.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) equipElytra(host);
        }
        SERVER.swap = rules.chestSwap();
        upkeep(host, rules);
        if (rules.mode() != Mode.Bounce && rules.stopInWater() && host.isTouchingWater()) {
            if (host.isGliding()) host.stopGliding();
            SERVER.wasGliding = false;
            return;
        }
        if (rules.mode() == Mode.Bounce) {
            if (!host.isClimbing() && !host.isTouchingWater() && hasElytra(host)) {
                if (rules.autoJump() && host.isOnGround()) host.jump();
                if (!host.isGliding() && !host.isOnGround()) {
                    if (active.jump() && !rules.manualTakeoff()) host.checkGliding();
                    else if (rules.restart() && (SERVER.wasGliding || SERVER.restartTicks > 0)) {
                        if (++SERVER.restartTicks >= rules.restartDelay()) {
                            host.checkGliding();
                            SERVER.restartTicks = 0;
                        }
                    }
                }
                if (host.isGliding()) {
                    if (rules.sprintConstantly()) host.setSprinting(true);
                    float yaw = switch (rules.yawLock()) {
                        case Smart -> Math.round((host.getYaw() + 1) / 45) * 45;
                        case Simple -> rules.yaw();
                        case None -> host.getYaw();
                    };
                    steer(active, host, yaw, rules.pitchLock() ? rules.pitch() : host.getPitch());
                }
            }
        } else if (rules.mode() == Mode.Pitch40) {
            if (!SERVER.pitchStarted && host.getY() >= rules.upperBound() && host.getY() - 40 >= rules.lowerBound()) {
                SERVER.pitchStarted = true;
            }
            if (SERVER.pitchStarted && host.isGliding()) {
                if (SERVER.pitchingDown && host.getY() <= rules.lowerBound()) SERVER.pitchingDown = false;
                else if (!SERVER.pitchingDown && host.getY() >= rules.upperBound()) SERVER.pitchingDown = true;
                if (!SERVER.pitchingDown) {
                    SERVER.pitch -= rules.rotateUp() + host.getRandom().nextFloat() - .5f;
                    if (SERVER.pitch < -54.77f) {
                        SERVER.pitch = -54.77f;
                        SERVER.pitchingDown = true;
                    }
                } else if (SERVER.pitch < 37.72f) {
                    SERVER.pitch += rules.rotateDown() + .5f * (host.getRandom().nextFloat() - .5f);
                }
                steer(active, host, host.getYaw(), SERVER.pitch);
            }
        } else if (rules.autoTakeOff() && hasElytra(host) && !host.isGliding()) {
            if (active.jump() && !SERVER.jumpHeld) SERVER.takeoffTicks = 1;
            if (SERVER.takeoffTicks > 0 && ++SERVER.takeoffTicks >= 8) {
                SERVER.takeoffTicks = 0;
                host.checkGliding();
            }
        } else {
            SERVER.takeoffTicks = 0;
        }
        SERVER.jumpHeld = active.jump();
        SERVER.wasGliding = host.isGliding();
        if (rules.mode() == Mode.Vanilla && rules.autoPilot() && rules.useFireworks() && host.isGliding()
                && host.getY() > rules.minimumHeight() && --SERVER.rocketTicks <= 0) {
            SERVER.rocketTicks = Math.round(rules.fireworkDelay() * 20);
            launchRocket(host);
        }
    }

    private static void steer(Request active, ServerPlayerEntity host, float yaw, float pitch) {
        host.setYaw(yaw);
        host.setPitch(pitch);
        rotation = new Rotation(active.server(), active.dimension(), active.player(), active.rules().mode(), yaw, pitch);
    }

    public static Vec3d velocity(LivingEntity entity, Vec3d velocity) {
        if (!(entity instanceof PlayerEntity player)) return velocity;
        var active = request(player);
        if (active == null || !hasElytra(player)) return velocity;
        Flight flight;
        PlayerInput input;
        if (player instanceof ServerPlayerEntity host && active.server()!=null && host.getEntityWorld().getServer() == active.server()
                && active.server().isOnThread() && active.server().isHost(host.getPlayerConfigEntry())) {
            flight = SERVER;
            input = host.getPlayerInput();
        } else if (player instanceof ClientPlayerEntity local && MinecraftClient.getInstance().player == local
                && MinecraftClient.getInstance().isOnThread()) {
            flight = CLIENT;
            input = local.input.playerInput;
        } else {
            return velocity;
        }

        var rules = active.rules();
        if (rules.mode() != Mode.Bounce && rules.stopInWater() && player.isTouchingWater()) return velocity;
        flight.bind(player, rules.mode());
        var next = velocity;
        if (rules.mode() == Mode.Vanilla) {
            var selectedInput = new PlayerInput(input.forward() || rules.autoPilot() && player.getY() > rules.minimumHeight(),
                    input.backward(),input.left(),input.right(),input.jump(),input.sneak(),input.sprint());
            next = flight.donor.move(player,selectedInput,velocity,rules);
        }
        var world = player.getEntityWorld();
        int cx = MathHelper.floor(player.getX() + next.x) >> 4;
        int cz = MathHelper.floor(player.getZ() + next.z) >> 4;
        if (rules.noUnloadedChunks() && !world.getChunkManager().isChunkLoaded(cx, cz)) {
            flight.donor.zeroAcceleration();
            next = new Vec3d(0, next.y, 0);
        }
        if (rules.mode() != Mode.Bounce && rules.noCrash() && next.horizontalLengthSquared() > 1.0e-8) {
            var start = player.getEntityPos();
            var end = start.add(new Vec3d(next.x, 0, next.z).normalize().multiply(rules.crashLookAhead()));
            if (world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player)).getType() == HitResult.Type.BLOCK) {
                next = new Vec3d(0, next.y, 0);
            }
        }
        if (rules.mode() != Mode.Bounce && rules.autoHover() && input.jump()) {
            var below = player.getBlockPos().down();
            var first = world.getBlockState(below);
            var second = world.getBlockState(below.down());
            if (!first.getCollisionShape(world, below).isEmpty() || !first.getFluidState().isEmpty()) {
                next = new Vec3d(velocity.x, player.getY() <= below.getY() + 1.34 ? 0 : -.03, velocity.z);
            } else if (!second.getCollisionShape(world, below.down()).isEmpty() || !second.getFluidState().isEmpty()) {
                next = new Vec3d(velocity.x, -.1, velocity.z);
            }
        }
        return next;
    }

    private static boolean hasElytra(PlayerEntity player) {
        return LivingEntity.canGlideWith(player.getEquippedStack(EquipmentSlot.CHEST), EquipmentSlot.CHEST);
    }

    private static void upkeep(ServerPlayerEntity player, Rules rules) {
        var inventory = player.getInventory();
        if (rules.replenish()) {
            int slot = rules.replenishSlot() - 1;
            if (!inventory.getStack(slot).isOf(Items.FIREWORK_ROCKET)) {
                int rocket = find(inventory, stack -> stack.isOf(Items.FIREWORK_ROCKET), 9, PlayerInventory.MAIN_SIZE);
                if (rocket != -1) {
                    var old = inventory.getStack(slot);
                    inventory.setStack(slot, inventory.getStack(rocket));
                    inventory.setStack(rocket, old);
                }
            }
        }
        var chest = player.getEquippedStack(EquipmentSlot.CHEST);
        if (rules.replace() && chest.isOf(Items.ELYTRA) && durability(chest) <= rules.replaceDurability()) {
            int slot = find(inventory, stack -> stack.isOf(Items.ELYTRA) && durability(stack) > rules.replaceDurability()
                    && LivingEntity.canGlideWith(stack, EquipmentSlot.CHEST), 0, PlayerInventory.MAIN_SIZE);
            swapChest(player, slot);
        }
    }

    private static int durability(ItemStack stack) {
        return stack.getMaxDamage() - stack.getDamage();
    }

    private static int find(PlayerInventory inventory, Predicate<ItemStack> matches, int start, int end) {
        for (int i = start; i < end; i++) {
            if (matches.test(inventory.getStack(i))) return i;
        }
        return -1;
    }

    private static void launchRocket(ServerPlayerEntity player) {
        var world = player.getEntityWorld();
        var stack = player.getOffHandStack();
        if (!stack.isOf(Items.FIREWORK_ROCKET)) {
            var inventory = player.getInventory();
            int slot = find(inventory, item -> item.isOf(Items.FIREWORK_ROCKET), 0, PlayerInventory.getHotbarSize());
            if (slot == -1) return;
            stack = inventory.getStack(slot);
        }
        if (world.spawnEntity(new FireworkRocketEntity(world, stack, player)) && !player.isCreative()) {
            stack.decrement(1);
        }
    }

    private static void equipElytra(ServerPlayerEntity player) {
        var inventory = player.getInventory();
        int slot = find(inventory, stack -> LivingEntity.canGlideWith(stack, EquipmentSlot.CHEST), 0, PlayerInventory.MAIN_SIZE);
        if (swapChest(player, slot)) {
            SERVER.returnSlot = slot;
            SERVER.originalChest = inventory.getStack(slot);
        }
    }

    private static void restoreChest(ServerPlayerEntity player) {
        if (SERVER.returnSlot < 0 || !player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) return;
        var inventory = player.getInventory();
        int slot = SERVER.returnSlot;
        if (inventory.getStack(slot) != SERVER.originalChest) {
            if (SERVER.originalChest.isEmpty()) return;
            slot = find(inventory, stack -> stack == SERVER.originalChest, 0, PlayerInventory.MAIN_SIZE);
        }
        if (slot >= 0) swapChest(player, slot);
    }

    private static boolean swapChest(ServerPlayerEntity player, int slot) {
        if (slot < 0 || net.minecraft.enchantment.EnchantmentHelper.hasAnyEnchantmentsWith(
                player.getEquippedStack(EquipmentSlot.CHEST), net.minecraft.component.EnchantmentEffectComponentTypes.PREVENT_ARMOR_CHANGE)) return false;
        var previous = player.getEquippedStack(EquipmentSlot.CHEST);
        var inventory = player.getInventory();
        player.equipStack(EquipmentSlot.CHEST, inventory.getStack(slot));
        inventory.setStack(slot, previous);
        return true;
    }

    private record Request(IntegratedServer server, RegistryKey<World> dimension, UUID player, Rules rules, boolean jump) {}
    private record Rotation(IntegratedServer server, RegistryKey<World> dimension, UUID player, Mode mode, float yaw, float pitch) {}

    private static final class Flight {
        PlayerEntity owner;
        RegistryKey<World> dimension;
        Mode mode;
        final dev.cinder.acoff.source.ElytraFlightMode donor = new dev.cinder.acoff.source.ElytraFlightMode();
        int takeoffTicks, restartTicks, rocketTicks;
        float pitch = 37.72f;
        boolean pitchStarted, pitchingDown = true, wasGliding, jumpHeld, activated;
        int returnSlot = -1;
        ItemStack originalChest = ItemStack.EMPTY;
        ElytraFlyModule.ChestSwap swap = ElytraFlyModule.ChestSwap.Never;

        void bind(PlayerEntity player, Mode next) {
            if (owner == player && mode == next && dimension == player.getEntityWorld().getRegistryKey()) return;
            if (owner != player) clear();
            else resetMotion();
            owner = player;
            mode = next;
            dimension = player.getEntityWorld().getRegistryKey();
        }

        void clear() {
            owner = null;
            dimension = null;
            mode = null;
            returnSlot = -1;
            activated = false;
            originalChest = ItemStack.EMPTY;
            swap = ElytraFlyModule.ChestSwap.Never;
            resetMotion();
        }
        void resetMotion() {
            donor.zeroAcceleration();
            takeoffTicks = restartTicks = rocketTicks = 0;
            pitch = 37.72f;
            pitchStarted = wasGliding = jumpHeld = false;
            pitchingDown = true;
        }
    }
}
