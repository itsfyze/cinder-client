package dev.cinder.basefinding.parity.setting.lite;

import dev.cinder.basefinding.parity.render.Color;
import dev.cinder.basefinding.parity.setting.Setting;

public final class ColorSetting extends LiteSetting {
   private final int initial;
   private int pendingArgb;
   private dev.cinder.basefinding.parity.setting.ColorSetting setting;

   public ColorSetting(String name, int argb) {
      super(name);
      this.initial = argb;
      this.pendingArgb = argb;
   }

   @Override
   protected Setting<?> create() {
      this.setting = new dev.cinder.basefinding.parity.setting.ColorSetting(this.name(), "", Color.fromPacked(this.initial));
      this.setting.set(Color.fromPacked(this.pendingArgb));
      this.setting.onChanged(v -> this.notifyChanged());
      return this.setting;
   }

   public int argb() {
      return this.setting == null ? this.pendingArgb : this.setting.get().packed();
   }

   public int rgb() {
      return this.argb() & 16777215;
   }

   public int argbWithAlpha(int alpha) {
      return (alpha & 0xFF) << 24 | this.rgb();
   }

   public void setArgb(int argb) {
      if (this.setting != null) {
         this.setting.set(Color.fromPacked(argb));
      } else {
         this.pendingArgb = argb;
      }
   }

   @Override
   public void resetToDefault() {
      this.pendingArgb = this.initial;
      super.resetToDefault();
   }

   public Color color() {
      return Color.fromPacked(this.argb());
   }
}
