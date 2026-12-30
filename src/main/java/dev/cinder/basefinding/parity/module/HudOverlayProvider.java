package dev.cinder.basefinding.parity.module;

import dev.cinder.basefinding.parity.gui.OverlayCanvas;

public interface HudOverlayProvider {
   boolean isHudOverlayEnabled();

   void renderHudOverlay(OverlayCanvas var1, float var2, float var3);
}
