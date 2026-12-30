package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockItem.class)
abstract class BlockPlacementEffectsMixin {
    @WrapOperation(method = "place(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/util/ActionResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;emitGameEvent(Lnet/minecraft/registry/entry/RegistryEntry;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/event/GameEvent$Emitter;)V"))
    private void cinder$localPlacement(World world, RegistryEntry<GameEvent> event, BlockPos position,
                                       GameEvent.Emitter emitter, Operation<Void> original,
                                       ItemPlacementContext context) {
        original.call(world, event, position, emitter);
        if (!world.isClient()) return;
        var client = MinecraftClient.getInstance();
        if (client.world == world && client.player != null && context.getPlayer() == client.player) {
            FabricVisualRuntime.blockPlaced(position);
        }
    }
}
