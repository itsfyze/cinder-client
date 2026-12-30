package dev.cinder.fabric.mixin;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(OrderedRenderCommandQueueImpl.class)
public interface EspQueueAccessor {
    @Accessor("batchingQueues") Int2ObjectAVLTreeMap<BatchingRenderCommandQueue> cinder$getBatchingQueues();
}
