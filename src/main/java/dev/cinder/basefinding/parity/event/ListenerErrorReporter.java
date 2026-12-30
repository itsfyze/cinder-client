package dev.cinder.basefinding.parity.event;

import java.util.WeakHashMap;
import java.util.Map;

final class ListenerErrorReporter {
   private static final int FULL_TRACE_LIMIT = 4;
   private static final int SUMMARY_INTERVAL = 256;
   private static final Map<ListenerHandle<?>, Integer> failureCounts = new WeakHashMap<>();

   private ListenerErrorReporter() {
   }

   static synchronized void report(ListenerHandle<?> handle, Event event, Exception ex) {
      int count = failureCounts.merge(handle, 1, Integer::sum);
      String owner = handle.owner() == null ? "<static>" : handle.owner().getClass().getName();
      if (count <= 4) {
         dev.cinder.fabric.CinderLog.warn("events",
            "Listener threw (failure #" + count + "): owner=" + owner
               + " event=" + event.getClass().getSimpleName()
               + " stage=" + handle.stage()
               + " priority=" + handle.priority(),
            ex);
      } else if (count % 256 == 0) {
         dev.cinder.fabric.CinderLog.warn("events",
            "Listener still failing (" + count + " total): owner=" + owner
               + " event=" + event.getClass().getSimpleName() + ": " + ex);
      }
   }
}
