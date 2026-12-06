package io.github.landrcy.minigames.api;

import org.bukkit.Material;

import java.util.Locale;
import java.util.Objects;

/**
 * Static metadata describing a registered minigame type.
 */
public record GameDefinition(
        String id,
        String displayName,
        String description,
        Material icon,
        int defaultMinPlayers,
        int defaultMaxPlayers,
        int countdownSeconds,
        int maxDurationSeconds,
        GameRules defaultRules
) {
    public GameDefinition {
        Objects.requireNonNull(id, "id must not be null");
        id = id.trim().toLowerCase(Locale.ROOT);
        if (id.isEmpty() || !id.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException("Game id must match [a-z0-9_-]+, got: " + id);
        }
        Objects.requireNonNull(displayName, "displayName must not be null");
        description = description == null ? "" : description;
        icon = icon == null ? Material.NETHER_STAR : icon;
        if (defaultMinPlayers < 1) {
            throw new IllegalArgumentException("defaultMinPlayers must be >= 1");
        }
        if (defaultMaxPlayers < defaultMinPlayers) {
            throw new IllegalArgumentException("defaultMaxPlayers must be >= defaultMinPlayers");
        }
        if (countdownSeconds < 0) {
            throw new IllegalArgumentException("countdownSeconds must be >= 0");
        }
        if (maxDurationSeconds < 0) {
            throw new IllegalArgumentException("maxDurationSeconds must be >= 0 (0 = unlimited)");
        }
        defaultRules = defaultRules == null ? GameRules.LOBBY_SAFE : defaultRules;
    }

    public static Builder builder(String id, String displayName) {
        return new Builder(id, displayName);
    }

    public static final class Builder {
        private final String id;
        private final String displayName;
        private String description = "";
        private Material icon = Material.NETHER_STAR;
        private int defaultMinPlayers = 2;
        private int defaultMaxPlayers = 8;
        private int countdownSeconds = 10;
        private int maxDurationSeconds = 300;
        private GameRules defaultRules = GameRules.LOBBY_SAFE;

        private Builder(String id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Builder icon(Material icon) {
            this.icon = icon;
            return this;
        }

        public Builder players(int minPlayers, int maxPlayers) {
            this.defaultMinPlayers = minPlayers;
            this.defaultMaxPlayers = maxPlayers;
            return this;
        }

        public Builder countdownSeconds(int seconds) {
            this.countdownSeconds = seconds;
            return this;
        }

        public Builder maxDurationSeconds(int seconds) {
            this.maxDurationSeconds = seconds;
            return this;
        }

        public Builder defaultRules(GameRules rules) {
            this.defaultRules = rules;
            return this;
        }

        public GameDefinition build() {
            return new GameDefinition(
                    id,
                    displayName,
                    description,
                    icon,
                    defaultMinPlayers,
                    defaultMaxPlayers,
                    countdownSeconds,
                    maxDurationSeconds,
                    defaultRules
            );
        }
    }
}
