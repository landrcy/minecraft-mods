package io.github.landrcy.minigames.arena;

import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Configurable arena instance bound to a registered minigame type.
 */
public final class Arena {

    private final String id;
    private String gameType;
    private String displayName;
    private String worldName;
    private int minPlayers;
    private int maxPlayers;
    private SpawnPoint lobbySpawn;
    private SpawnPoint spectatorSpawn;
    private final List<SpawnPoint> gameSpawns = new ArrayList<>();
    private ArenaBounds bounds;
    private SpawnPoint corner1;
    private SpawnPoint corner2;
    private final Map<String, Object> metadata = new LinkedHashMap<>();

    public Arena(String id, String gameType, String worldName, int minPlayers, int maxPlayers) {
        Objects.requireNonNull(id, "id must not be null");
        this.id = id.trim().toLowerCase(Locale.ROOT);
        if (this.id.isEmpty() || !this.id.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException("Arena id must match [a-z0-9_-]+, got: " + id);
        }
        this.gameType = Objects.requireNonNull(gameType, "gameType must not be null").trim().toLowerCase(Locale.ROOT);
        this.displayName = id;
        this.worldName = Objects.requireNonNull(worldName, "worldName must not be null");
        this.minPlayers = Math.max(1, minPlayers);
        this.maxPlayers = Math.max(this.minPlayers, maxPlayers);
    }

    public String getId() {
        return id;
    }

    public String getGameType() {
        return gameType;
    }

    public void setGameType(String gameType) {
        this.gameType = Objects.requireNonNull(gameType).trim().toLowerCase(Locale.ROOT);
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = (displayName == null || displayName.isBlank()) ? id : displayName;
    }

    public String getWorldName() {
        return worldName;
    }

    public void setWorldName(String worldName) {
        this.worldName = Objects.requireNonNull(worldName);
    }

    public int getMinPlayers() {
        return minPlayers;
    }

    public void setMinPlayers(int minPlayers) {
        this.minPlayers = Math.max(1, minPlayers);
        if (this.maxPlayers < this.minPlayers) {
            this.maxPlayers = this.minPlayers;
        }
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public void setMaxPlayers(int maxPlayers) {
        this.maxPlayers = Math.max(this.minPlayers, maxPlayers);
    }

    public Optional<SpawnPoint> getLobbySpawn() {
        return Optional.ofNullable(lobbySpawn);
    }

    public void setLobbySpawn(SpawnPoint lobbySpawn) {
        this.lobbySpawn = lobbySpawn;
        if (lobbySpawn != null) {
            this.worldName = lobbySpawn.worldName();
        }
    }

    public Optional<SpawnPoint> getSpectatorSpawn() {
        return Optional.ofNullable(spectatorSpawn);
    }

    public void setSpectatorSpawn(SpawnPoint spectatorSpawn) {
        this.spectatorSpawn = spectatorSpawn;
    }

    public List<SpawnPoint> getGameSpawns() {
        return Collections.unmodifiableList(gameSpawns);
    }

    public void addGameSpawn(SpawnPoint spawn) {
        gameSpawns.add(Objects.requireNonNull(spawn));
    }

    public void clearGameSpawns() {
        gameSpawns.clear();
    }

    public Optional<ArenaBounds> getBounds() {
        return Optional.ofNullable(bounds);
    }

    public void setBounds(ArenaBounds bounds) {
        this.bounds = bounds;
    }

    /** Sets corner 1 and recomputes {@link #getBounds()} if corner 2 is also set in the same world. */
    public void setCorner1(SpawnPoint point) {
        this.corner1 = Objects.requireNonNull(point);
        recomputeBounds();
    }

    /** Sets corner 2 and recomputes {@link #getBounds()} if corner 1 is also set in the same world. */
    public void setCorner2(SpawnPoint point) {
        this.corner2 = Objects.requireNonNull(point);
        recomputeBounds();
    }

    private void recomputeBounds() {
        if (corner1 != null && corner2 != null && corner1.worldName().equals(corner2.worldName())) {
            this.bounds = new ArenaBounds(
                    corner1.worldName(),
                    (int) Math.floor(corner1.x()),
                    (int) Math.floor(corner1.y()),
                    (int) Math.floor(corner1.z()),
                    (int) Math.floor(corner2.x()),
                    (int) Math.floor(corner2.y()),
                    (int) Math.floor(corner2.z())
            );
        }
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public Optional<String> getMetadataString(String key) {
        Object val = metadata.get(key);
        return val == null ? Optional.empty() : Optional.of(String.valueOf(val));
    }

    public int getMetadataInt(String key, int defaultValue) {
        Object val = metadata.get(key);
        if (val instanceof Number number) {
            return number.intValue();
        }
        return defaultValue;
    }

    /**
     * Checks whether this arena has all required spawns and a loaded world to host sessions.
     */
    public boolean isReady() {
        return lobbySpawn != null
                && !gameSpawns.isEmpty()
                && Bukkit.getWorld(worldName) != null;
    }

    /**
     * Returns a human-readable list of missing setup requirements, or empty if ready.
     */
    public List<String> getMissingSetupSteps() {
        List<String> missing = new ArrayList<>();
        if (Bukkit.getWorld(worldName) == null) {
            missing.add("world '" + worldName + "' is not loaded");
        }
        if (lobbySpawn == null) {
            missing.add("lobby spawn not set (/mg admin setlobby " + id + ")");
        }
        if (gameSpawns.isEmpty()) {
            missing.add("no game spawns added (/mg admin addspawn " + id + ")");
        }
        return missing;
    }
}
