package dev.cinder.basefinding.parity.event;

@FunctionalInterface
public interface Listener<E extends Event> {
   void invoke(E var1);
}
