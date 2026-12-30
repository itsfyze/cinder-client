package dev.cinder.dropdown.client.module;

import java.util.List;
import dev.cinder.dropdown.client.setting.KeybindSetting;
import dev.cinder.dropdown.client.setting.Setting;

/** Java-facing contract for the dropdown UI; live state is provided by CinderDropdownBridge. */
public abstract class Module {
  private final KeybindSetting keybind = new KeybindSetting("Keybind", "Module keybind", -1);
  public Module() {}
  public abstract String getName();
  public abstract String getDescription();
  /** Stable identifier used for persistence; defaults to the display name. */
  public String getId() { return getName(); }
  public abstract boolean isEnabled();
  public abstract void setEnabled(boolean enabled);
  public abstract List<Setting<?>> getSettings();
  public KeybindSetting getKeybindSetting() { return keybind; }
  public void toggle() { setEnabled(!isEnabled()); }
}
