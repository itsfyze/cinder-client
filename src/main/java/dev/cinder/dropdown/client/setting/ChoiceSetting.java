package dev.cinder.dropdown.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;

public class ChoiceSetting extends Setting<String> {
  private final List<String> choices;
  public ChoiceSetting(String name, String description, String value, String[] choices) {
    super(name, description, value);
    this.choices = List.of(choices);
    if (!this.choices.contains(value)) throw new IllegalArgumentException("Default value must be one of the choices");
  }
  public List<String> getChoices() { return choices; }
  public boolean isSelected(String value) { return getValue().equals(value); }
  public void cycleNext() { setValue(choices.get((choices.indexOf(getValue()) + 1) % choices.size())); }
  @Override public JsonElement toJson() { return new JsonPrimitive(getValue()); }
  @Override public void fromJson(JsonElement value) { if (value != null && value.isJsonPrimitive() && choices.contains(value.getAsString())) setValue(value.getAsString()); }
}
