package dev.cinder.basefinding.parity.gui;
public final class GuiPalette {
   private GuiPalette() {}
   public static int abgr(int argb) { return argb & -16711936 | argb >> 16 & 0xFF | (argb & 0xFF) << 16; }
}