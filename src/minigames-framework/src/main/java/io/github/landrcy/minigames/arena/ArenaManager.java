package io.github.landrcy.minigames.arena;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;

/**
 * Loads, manages, and persists {@link Arena} configurations in {@code arenas.yml}.
 */
public final class ArenaManager {

    private final JavaPlugin plugin;
    private final File arenasFile;
    private final Map<String, Arena> arenas = new LinkedHashMap<>();

    public ArenaManager(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin must not be null");
        this.arenasFile = new File(plugin.getDataFolder(), "arenas.yml");
    }

    public void load() {
        arenas.clear();
        if (!arenasFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(arenasFile);
        ConfigurationSection root = yaml.getConfigurationSection("arenas");
        if (root == null) {
            return;
        }

        for (String id : root.getKeys(false)) {
            ConfigurationSection sec = root.getConfigurationSection(id);
            if (sec == null) {
                continue;
            }
            String gameType = sec.getString("game-type");
            String worldName = sec.getString("world", "world");
            if (gameType == null || gameType.isBlank()) {
                plugin.getLogger().warning("Skipping arena '" + id + "' because game-type is missing.");
                continue;
            }

            int minPlayers = sec.getInt("min-players", 2);
            int maxPlayers = sec.getInt("max-players", 8);
            Arena arena;
            try {
                arena = new Arena(id, gameType, worldName, minPlayers, maxPlayers);
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Skipping invalid arena '" + id + "': " + ex.getMessage());
                continue;
            }

            arena.setDisplayName(sec.getString("display-name", id));
            SpawnPoint.loadFrom(sec.getConfigurationSection("lobby-spawn")).ifPresent(arena::setLobbySpawn);
            SpawnPoint.loadFrom(sec.getConfigurationSection("spectator-spawn")).ifPresent(arena::setSpectatorSpawn);
            ArenaBounds.loadFrom(sec.getConfigurationSection("bounds")).ifPresent(arena::setBounds);

            ConfigurationSection spawnsSec = sec.getConfigurationSection("game-spawns");
            if (spawnsSec != null) {
                for (String key : spawnsSec.getKeys(false)) {
                    SpawnPoint.loadFrom(spawnsSec.getConfigurationSection(key))
                            .ifPresent(arena::addGameSpawn);
                }
            }

            ConfigurationSection metaSec = sec.getConfigurationSection("metadata");
            if (metaSec != null) {
                for (String key : metaSec.getKeys(false)) {
                    arena.getMetadata().put(key, metaSec.get(key));
                }
            }

            arenas.put(arena.getId(), arena);
        }
        plugin.getLogger().info("Loaded " + arenas.size() + " arena(s) from arenas.yml");
    }

    public void save() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Failed to create plugin data folder: " + plugin.getDataFolder());
        }

        YamlConfiguration yaml = new YamlConfiguration();
        for (Arena arena : arenas.values()) {
            String base = "arenas." + arena.getId();
            yaml.set(base + ".game-type", arena.getGameType());
            yaml.set(base + ".display-name", arena.getDisplayName());
            yaml.set(base + ".world", arena.getWorldName());
            yaml.set(base + ".min-players", arena.getMinPlayers());
            yaml.set(base + ".max-players", arena.getMaxPlayers());

            arena.getLobbySpawn().ifPresent(sp -> sp.saveTo(yaml.createSection(base + ".lobby-spawn")));
            arena.getSpectatorSpawn().ifPresent(sp -> sp.saveTo(yaml.createSection(base + ".spectator-spawn")));
            arena.getBounds().ifPresent(b -> b.saveTo(yaml.createSection(base + ".bounds")));

            List<SpawnPoint> spawns = arena.getGameSpawns();
            if (!spawns.isEmpty()) {
                ConfigurationSection spawnsSec = yaml.createSection(base + ".game-spawns");
                for (int i = 0; i < spawns.size(); i++) {
                    spawns.get(i).saveTo(spawnsSec.createSection("spawn_" + i));
                }
            }

            if (!arena.getMetadata().isEmpty()) {
                ConfigurationSection metaSec = yaml.createSection(base + ".metadata");
                arena.getMetadata().forEach(metaSec::set);
            }
        }

        try {
            yaml.save(arenasFile);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not save arenas.yml", ex);
        }
    }

    public Arena createArena(String id, String gameType, String worldName, int minPlayers, int maxPlayers) {
        String normalized = normalize(id);
        if (arenas.containsKey(normalized)) {
            throw new IllegalStateException("An arena with id '" + normalized + "' already exists.");
        }
        Arena arena = new Arena(normalized, gameType, worldName, minPlayers, maxPlayers);
        arenas.put(arena.getId(), arena);
        save();
        return arena;
    }

    public boolean deleteArena(String id) {
        if (id == null) {
            return false;
        }
        boolean removed = arenas.remove(normalize(id)) != null;
        if (removed) {
            save();
        }
        return removed;
    }

    public Optional<Arena> getArena(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(arenas.get(normalize(id)));
    }

    public Collection<Arena> getAllArenas() {
        return Collections.unmodifiableCollection(arenas.values());
    }

    public List<Arena> getArenasByGameType(String gameType) {
        String normalized = normalize(gameType);
        return arenas.values().stream()
                .filter(arena -> arena.getGameType().equals(normalized))
                .toList();
    }

    public Set<String> getArenaIds() {
        return Collections.unmodifiableSet(arenas.keySet());
    }

    private static String normalize(String id) {
        return id.trim().toLowerCase(Locale.ROOT);
    }
}
