package dev.cinder.dropdown.client.module;

public enum ModuleCategory {
  CINDER("Cinder", "cinder"),
  PLAYER("Player", "player"),
  COMBAT("Combat", "combat"),
  RENDER("Render", "render"),
  VISUALS("Visuals", "visuals"),
  AC_OFF("AC Off", "anti_cheat"),
  WORLD("World", "world"),
  CLIENT("Client", "client"),
  OTHER("Other", "misc"),
  MOVEMENT("Movement", "movement"),
  HOTKEY("Hotkey", "hotkey"),
  MINIGAMES("Minigames", "minigames"),
  CONFIG("Config", "config"),
  SUMO("Sumo", "sumo"),
  BASE_FINDER("Base Finding", "base_finder");

  private final String displayName;
  private final String iconId;

  ModuleCategory(String displayName, String iconId) {
    this.displayName = displayName;
    this.iconId = iconId;
  }

  public String getDisplayName() { return displayName; }
  public String getIconId() { return iconId; }
}
