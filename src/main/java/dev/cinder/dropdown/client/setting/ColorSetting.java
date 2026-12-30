package dev.cinder.dropdown.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

public class ColorSetting extends Setting<Integer> {
  public boolean enabled;
  public boolean enabled2;
  public boolean enabled3;
  public ColorSetting(String name, String description, int value) { super(name, description, value); }
  public ColorSetting getColorSetting() { return getColorSetting(false); }
  public ColorSetting getColorSetting(boolean followTheme) { enabled = enabled2 = true; enabled3 = followTheme; return this; }
  public Integer getInteger() { return getValue(); }
  public void apply(Integer value) { setValue(value); }
  @Override public void resetToDefault() { super.resetToDefault(); enabled2 = enabled; }
  public int computeInt() { return getInteger() >>> 16 & 255; }
  public int computeInt2() { return getInteger() >>> 8 & 255; }
  public int computeInt3() { return getInteger() & 255; }
  public int computeInt4() { return getInteger() >>> 24 & 255; }
  public void setRed(int value) { setValue((getInteger() & 0xFF00FFFF) | ((value & 255) << 16)); }
  public void apply2(int value) { setValue((getInteger() & 0xFFFF00FF) | ((value & 255) << 8)); }
  public void apply3(int value) { setValue((getInteger() & 0xFFFFFF00) | (value & 255)); }
  public String getString() { return String.format("#%06X", getInteger() & 0xFFFFFF); }
  @Override public JsonElement toJson() {
    if (!enabled) return new JsonPrimitive(getValue());
    JsonObject value = new JsonObject(); value.addProperty("color", getValue()); value.addProperty("followTheme", enabled2); return value;
  }
  @Override public void fromJson(JsonElement value) {
    if (value == null) return;
    if (value.isJsonObject()) {
      JsonObject object = value.getAsJsonObject();
      if (object.has("color")) { setValue(object.get("color").getAsInt()); enabled2 = enabled && object.has("followTheme") && object.get("followTheme").getAsBoolean(); }
    } else if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
      setValue(value.getAsInt()); enabled2 = enabled && getValue().equals(defaultValue);
    }
  }
  @Override public void setValue(Integer value) { super.setValue(value); enabled2 = false; }
  @Override public Integer getValue() { return super.getValue(); }
}
