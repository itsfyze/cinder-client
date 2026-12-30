package dev.cinder.dropdown.client.module;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

/** Runtime bridge registry populated from Cinder's own module/settings registry. */
public final class DropdownRegistry {
  private static final Map<ModuleCategory, List<Module>> MODULES = new EnumMap<>(ModuleCategory.class);
  private static final Set<String> FAVORITES = new LinkedHashSet<>();
  private static final int FAVORITES_LIMIT = 64;
  private static final int FAVORITES_FILE_LIMIT = 8192;
  private static Runnable save = () -> {};
  private DropdownRegistry() {}

  public static synchronized void install(Map<ModuleCategory, ? extends List<Module>> modules, Runnable saveAction) {
    MODULES.clear();
    modules.forEach((category, list) -> MODULES.put(category, List.copyOf(list)));
    save = saveAction == null ? () -> {} : saveAction;
    loadFavorites();
  }

  public static synchronized List<Module> getModules(ModuleCategory category) {
    return MODULES.getOrDefault(category, Collections.emptyList());
  }

  public static synchronized void save() { save.run(); }

  /** Stable id for persistence; null when the module is unknown. */
  public static synchronized String idOf(Module module) {
    if (module == null) return null;
    for (List<Module> list : MODULES.values())
      for (Module candidate : list) if (candidate == module) return candidate.getId();
    return null;
  }

  public static synchronized boolean isFavorite(Module module) {
    String id = idOf(module);
    return id != null && FAVORITES.contains(id);
  }

  public static synchronized void toggleFavorite(Module module) {
    String id = idOf(module);
    if (id == null) return;
    if (!FAVORITES.remove(id)) {
      if (FAVORITES.size() >= FAVORITES_LIMIT) return;
      FAVORITES.add(id);
    }
    persistFavorites();
  }

  /** Favorited modules in registry order; ids without a live module are skipped. */
  public static synchronized List<Module> favoriteModules() {
    List<Module> favorites = new ArrayList<>();
    for (String id : FAVORITES)
      for (List<Module> list : MODULES.values())
        for (Module candidate : list)
          if (candidate.getId().equals(id)) { favorites.add(candidate); break; }
    return List.copyOf(favorites);
  }

  public static synchronized boolean hasFavorites() { return !FAVORITES.isEmpty(); }

  private static void loadFavorites() {
    FAVORITES.clear();
    try {
      Path file = favoritesPath();
      if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return;
      byte[] bytes = Files.readAllBytes(file);
      if (bytes.length > FAVORITES_FILE_LIMIT) {
        LoggerFactory.getLogger("Cinder").warn("Cinder favorites file exceeds {} bytes; ignored", FAVORITES_FILE_LIMIT);
        return;
      }
      JsonElement parsed = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
      if (!parsed.isJsonArray()) return;
      for (JsonElement element : parsed.getAsJsonArray()) {
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) continue;
        String id = element.getAsString();
        if (!id.isBlank() && id.length() <= 64 && FAVORITES.size() < FAVORITES_LIMIT) FAVORITES.add(id);
      }
    } catch (Exception failure) {
      LoggerFactory.getLogger("Cinder").warn("Could not read the Cinder favorites file", failure);
    }
  }

  private static void persistFavorites() {
    try {
      Path file = favoritesPath();
      JsonArray array = new JsonArray();
      for (String id : FAVORITES) array.add(id);
      String text = array.toString();
      if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
          && text.equals(Files.readString(file, StandardCharsets.UTF_8))) return;
      if (file.getParent() != null) Files.createDirectories(file.getParent());
      Path temp = Files.createTempFile(file.getParent(), ".cinder-favorites-", ".tmp");
      try {
        Files.writeString(temp, text, StandardCharsets.UTF_8);
        dev.cinder.fabric.PortableFileMoves.moveReplacing(temp, file);
      } finally {
        Files.deleteIfExists(temp);
      }
    } catch (Exception failure) {
      LoggerFactory.getLogger("Cinder").warn("Could not save the Cinder favorites file", failure);
    }
  }

  private static Path favoritesPath() {
    return FabricLoader.getInstance().getConfigDir().resolve("cinder-favorites.json");
  }
}
