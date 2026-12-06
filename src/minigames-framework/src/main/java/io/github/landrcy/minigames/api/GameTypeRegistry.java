package io.github.landrcy.minigames.api;

import io.github.landrcy.minigames.arena.Arena;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Central registry mapping game type IDs (e.g. {@code "spleef"}, {@code "duels"}) to their
 * {@link GameDefinition} and {@link MinigameFactory}.
 */
public final class GameTypeRegistry {

    public record Entry(GameDefinition definition, MinigameFactory factory) {
        public Entry {
            Objects.requireNonNull(definition, "definition must not be null");
            Objects.requireNonNull(factory, "factory must not be null");
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public void register(GameDefinition definition, MinigameFactory factory) {
        Objects.requireNonNull(definition, "definition must not be null");
        Objects.requireNonNull(factory, "factory must not be null");
        String id = definition.id();
        if (entries.containsKey(id)) {
            throw new IllegalStateException("Minigame type already registered: " + id);
        }
        entries.put(id, new Entry(definition, factory));
    }

    public boolean unregister(String id) {
        if (id == null) {
            return false;
        }
        return entries.remove(normalize(id)) != null;
    }

    public boolean isRegistered(String id) {
        return id != null && entries.containsKey(normalize(id));
    }

    public Optional<GameDefinition> getDefinition(String id) {
        return getEntry(id).map(Entry::definition);
    }

    public Optional<Entry> getEntry(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(entries.get(normalize(id)));
    }

    public Minigame createInstance(String id, Arena arena) {
        Entry entry = getEntry(id)
                .orElseThrow(() -> new IllegalArgumentException("Unknown minigame type: " + id));
        return entry.factory().create(entry.definition(), arena);
    }

    public Collection<GameDefinition> getDefinitions() {
        return entries.values().stream()
                .map(Entry::definition)
                .toList();
    }

    public Set<String> getRegisteredIds() {
        return Collections.unmodifiableSet(entries.keySet());
    }

    public int size() {
        return entries.size();
    }

    private static String normalize(String id) {
        return id.trim().toLowerCase(Locale.ROOT);
    }
}
