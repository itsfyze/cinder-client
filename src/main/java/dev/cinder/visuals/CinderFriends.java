package dev.cinder.visuals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Local-only Cinder friends list. Minecraft profile names are matched
 * case-insensitively; no account/session data is requested or transmitted.
 */
public final class CinderFriends {
    private static final int MAX_FRIENDS = 500;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    public record Entry(String name, UUID uuid) {}
    public enum Change { ADDED, REMOVED, FULL, INVALID }

    public boolean middleClick = true;

    /** Java 3-16 character usernames or Geyser-style prefixed usernames. */
    public static boolean validName(String value) {
        if (value == null || value.length() > 32) return false;
        String name = value.strip();
        return name.matches("[A-Za-z0-9_]{3,16}") ||
            name.matches("\\.[A-Za-z0-9_]{3,16}");
    }

    public synchronized boolean add(String name) {
        if (!validName(name) || contains(name) || entries.size() >= MAX_FRIENDS) return false;
        String value = name.strip();
        entries.put(key(value), new Entry(value, null));
        return true;
    }

    public synchronized Change toggle(UUID uuid, String name) {
        if (!validName(name) || uuid == null) return Change.INVALID;
        String value = name.strip();
        boolean removed = entries.remove(uuid.toString()) != null;
        if (entries.remove(key(value)) != null || removed) return Change.REMOVED;
        if (entries.size() >= MAX_FRIENDS) return Change.FULL;
        entries.put(uuid.toString(), new Entry(value, uuid));
        return Change.ADDED;
    }

    public synchronized boolean remove(String name) {
        return name != null && entries.values().removeIf(entry -> entry.name().equalsIgnoreCase(name.strip()));
    }

    public synchronized boolean contains(String name) {
        return name != null && entries.values().stream().anyMatch(entry -> entry.name().equalsIgnoreCase(name.strip()));
    }

    public synchronized boolean contains(UUID uuid, String name) {
        return (uuid != null && entries.containsKey(uuid.toString())) || (name != null && entries.containsKey(key(name)));
    }

    public synchronized List<String> list() {
        return entries.values().stream().map(Entry::name).distinct().toList();
    }

    public synchronized List<Entry> snapshot() {
        return List.copyOf(entries.values());
    }

    public synchronized int size() { return entries.size(); }

    public synchronized void replace(Iterable<Entry> values) {
        entries.clear();
        for (Entry entry : values) {
            if (!validName(entry.name()) || entries.size() >= MAX_FRIENDS) continue;
            String id = entry.uuid() == null ? key(entry.name()) : entry.uuid().toString();
            entries.putIfAbsent(id, entry);
        }
    }

    private static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }
}
