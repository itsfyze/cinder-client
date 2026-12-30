package dev.cinder.visuals;
/** Code-only module. Cinder's existing module manager and GUI own settings and toggles. */
public abstract class VisualModule {
 private boolean enabled;
 private Runnable disableListener = () -> {};
 public final void setDisableListener(Runnable listener) { disableListener = java.util.Objects.requireNonNull(listener); }
 public abstract String id();
 public final boolean enabled(){return enabled;}
 public final void setEnabled(boolean on) {
  if (enabled == on) return;
  enabled = on;
  if (!on) {
   disable();
   return;
  }
  try {
   onEnabled();
  } catch (RuntimeException | Error failure) {
   if (enabled) {
    enabled = false;
    try { disable(); }
    catch (RuntimeException | Error cleanup) {
     if (cleanup != failure) failure.addSuppressed(cleanup);
    }
   }
   throw failure;
  }
 }

 private void disable() {
  try { clear(); }
  catch (RuntimeException | Error failure) {
   try { disableListener.run(); }
   catch (RuntimeException | Error cleanup) {
    if (cleanup != failure) failure.addSuppressed(cleanup);
   }
   throw failure;
  }
  disableListener.run();
 }
 protected void onEnabled(){}
 public void clear(){}
 public void tick(VisualContext context,VisualRenderer renderer){}
 /** Called from a Cinder render hook on the correct Minecraft render thread. */
 public void frame(VisualContext context,VisualRenderer renderer){}
 public void event(VisualEvent event,VisualContext context,VisualRenderer renderer){}
 protected static float clamp(float n,float lo,float hi){return Math.max(lo,Math.min(hi,n));}
}

