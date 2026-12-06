package io.github.landrcy.minigames.api;

/**
 * Lifecycle states of a {@link io.github.landrcy.minigames.session.GameSession}.
 */
public enum GameState {
    /** Arena is idle or waiting for enough players to reach minPlayers. */
    WAITING,
    /** Minimum player threshold reached; pre-game countdown is ticking. */
    STARTING,
    /** Match is actively running and minigame gameplay hooks are live. */
    ACTIVE,
    /** Match finished; celebrating winners briefly before restoring players and resetting. */
    ENDING,
    /** Rolling back modified arena blocks and restoring participant states. */
    RESETTING;

    public boolean isJoinable() {
        return this == WAITING || this == STARTING;
    }

    public boolean isRunning() {
        return this == STARTING || this == ACTIVE || this == ENDING;
    }
}
