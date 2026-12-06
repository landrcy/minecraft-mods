package io.github.landrcy.minigames.api;

import io.github.landrcy.minigames.arena.Arena;

/**
 * Factory creating a fresh {@link Minigame} instance for a given {@link Arena}.
 */
@FunctionalInterface
public interface MinigameFactory {
    Minigame create(GameDefinition definition, Arena arena);
}
