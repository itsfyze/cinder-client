package dev.cinder.basefinding.parity.event.impl;

import dev.cinder.basefinding.parity.event.Event;
import dev.cinder.basefinding.parity.event.EventType;
import net.minecraft.network.packet.Packet;

public final class PacketAppliedEvent extends Event {
   public static final EventType<PacketAppliedEvent> TYPE = new EventType<>("PacketAppliedEvent");
   public Packet<?> packet;
   private static final PacketAppliedEvent INSTANCE = new PacketAppliedEvent();

   private PacketAppliedEvent() {
   }

   public static void dispatch(Packet<?> packet) {
      if (TYPE.hasPreListeners()) {
         INSTANCE.packet = packet;
         try {
            TYPE.dispatch(INSTANCE);
         } finally {
            INSTANCE.packet = null;
         }
      }
   }
}
