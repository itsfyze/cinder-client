package dev.cinder.basefinding.parity.event.impl;

import dev.cinder.basefinding.parity.event.Event;
import dev.cinder.basefinding.parity.event.EventType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;

public final class BlockUpdateEvent extends Event {
   public static final EventType<BlockUpdateEvent> TYPE = new EventType<>("BlockUpdateEvent");
   public BlockPos pos;
   public BlockState oldState;
   public BlockState newState;
   private static final BlockUpdateEvent INSTANCE = new BlockUpdateEvent();

   private BlockUpdateEvent() {
   }

   public static void dispatch(BlockPos pos, BlockState oldState, BlockState newState) {
      if (TYPE.hasPreListeners()) {
         INSTANCE.pos = pos;
         INSTANCE.oldState = oldState;
         INSTANCE.newState = newState;
         try {
            TYPE.dispatch(INSTANCE);
         } finally {
            INSTANCE.pos = null;
            INSTANCE.oldState = null;
            INSTANCE.newState = null;
         }
      }
   }
}
