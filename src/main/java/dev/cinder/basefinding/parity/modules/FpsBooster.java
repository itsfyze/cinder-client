package dev.cinder.basefinding.parity.modules;
import dev.cinder.basefinding.parity.compat.ParityHost;
public final class FpsBooster {
   private FpsBooster() {}
   public static boolean optimizationsEnabled() { return ParityHost.optimizing(); }
   public static long scanBudgetNanos() { return ParityHost.scanBudgetNanos(); }
   public static boolean frustumCulling() { return ParityHost.frustumCulling(); }
}