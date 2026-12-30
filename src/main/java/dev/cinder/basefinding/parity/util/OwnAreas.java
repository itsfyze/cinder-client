package dev.cinder.basefinding.parity.util;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.cinder.basefinding.parity.compat.ParityHost;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.client.MinecraftClient;

public final class OwnAreas {
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("cinder-areas.json");
   private static final Gson GSON = new Gson();
   private static final Map<String, Set<Long>> AREAS = new HashMap<>();
   private static final int MAX_BYTES = 8 * 1024 * 1024;
   private static boolean writable = true;
   private static boolean loaded;

   private OwnAreas() {
   }

   public static String currentKey() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null) {
         return null;
      }

      String server;
      if (mc.getCurrentServerEntry() != null) {
         server = mc.getCurrentServerEntry().address.toLowerCase();
      } else if (mc.getServer() != null) {
         server = "singleplayer:" + mc.getServer().getSaveProperties().getLevelName();
      } else {
         server = "unknown";
      }

      return server + "|" + mc.world.getRegistryKey().getValue();
   }

   public static synchronized Set<Long> get(String key) {
      load();
      return AREAS.computeIfAbsent(key, k -> new HashSet<>());
   }

   public static synchronized void add(String key, ChunkPos pos) {
      if (get(key).add(pos.toLong())) {
         save();
      }
   }

   public static synchronized void clear(String key) {
      if (!get(key).isEmpty()) {
         AREAS.get(key).clear();
         save();
      }
   }

   public static synchronized void reset() {
      AREAS.clear();
      loaded = false;
      writable = true;
   }

   public static synchronized boolean isNear(String key, ChunkPos pos, int radius) {
      for (long packed : get(key)) {
         int x = ChunkPos.getPackedX(packed);
         int z = ChunkPos.getPackedZ(packed);
         if (Math.abs(x - pos.x) <= radius && Math.abs(z - pos.z) <= radius) {
            return true;
         }
      }

      return false;
   }

   private static void load() {
      if (!loaded) {
         loaded = true;
         if (!Files.notExists(FILE, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            try {
               if (!Files.isRegularFile(FILE, java.nio.file.LinkOption.NOFOLLOW_LINKS))
                  throw new java.io.IOException("Expected a regular areas file");
               byte[] bytes;
               try (var in = Files.newInputStream(FILE, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                  bytes = in.readNBytes(MAX_BYTES + 1);
               }
               if (bytes.length > MAX_BYTES) throw new java.io.IOException("Areas file exceeds the size limit");
               String text = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
               var reader = new com.google.gson.stream.JsonReader(new java.io.StringReader(text));
               reader.setStrictness(com.google.gson.Strictness.STRICT);
               reader.setNestingLimit(4);
               JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
               if (reader.peek() != com.google.gson.stream.JsonToken.END_DOCUMENT)
                  throw new java.io.IOException("Expected one areas object");

               for (Entry<String, JsonElement> entry : root.entrySet()) {
                  Set<Long> set = new HashSet<>();

                  for (JsonElement element : entry.getValue().getAsJsonArray()) {
                     set.add(element.getAsLong());
                  }

                  AREAS.put(entry.getKey(), set);
               }
            } catch (Exception e) {
               writable = false;
               AREAS.clear();
               ParityHost.LOG.error("Could not load own areas. The file will be preserved", e);
            }
         }
      }
   }

   private static void save() {
      if (!writable) return;
      JsonObject root = new JsonObject();

      for (Entry<String, Set<Long>> entry : AREAS.entrySet()) {
         if (!entry.getValue().isEmpty()) {
            JsonArray array = new JsonArray();

            for (long packed : entry.getValue()) {
               array.add(packed);
            }

            root.add(entry.getKey(), array);
         }
      }

      try {
         Files.createDirectories(FILE.getParent());
         if (Files.isSymbolicLink(FILE)) throw new java.io.IOException("Linked areas file");
         byte[] bytes = GSON.toJson(root).getBytes(StandardCharsets.UTF_8);
         if (bytes.length > MAX_BYTES) throw new java.io.IOException("Areas file exceeds the size limit");
         var temp = Files.createTempFile(FILE.getParent(), ".cinder-areas-", ".tmp");
         try {
            Files.write(temp, bytes);
            try {
               Files.move(temp, FILE, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                       java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
               Files.move(temp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
         } finally {
            Files.deleteIfExists(temp);
         }
      } catch (Exception e) {
         ParityHost.LOG.error("Could not save own areas", e);
      }
   }
}
