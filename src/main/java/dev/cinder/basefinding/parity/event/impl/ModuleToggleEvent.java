package dev.cinder.basefinding.parity.event.impl;

import dev.cinder.basefinding.parity.event.Event;
import dev.cinder.basefinding.parity.event.EventType;
import dev.cinder.basefinding.parity.module.BusModule;

public final class ModuleToggleEvent extends Event {
   public static final EventType<ModuleToggleEvent> TYPE = new EventType<>("ModuleToggleEvent");
   private static int silentDepth;
   public final BusModule module;
   public final boolean enabled;

   private ModuleToggleEvent(BusModule module, boolean enabled) {
      this.module = module;
      this.enabled = enabled;
   }

   public static void dispatch(BusModule module) {
      if (silentDepth <= 0 && TYPE.hasPreListeners()) {
         TYPE.dispatch(new ModuleToggleEvent(module, module.isEnabled()));
      }
   }

   public static void silently(Runnable changes) {
      silentDepth++;

      try {
         changes.run();
      } finally {
         silentDepth--;
      }
   }
}
