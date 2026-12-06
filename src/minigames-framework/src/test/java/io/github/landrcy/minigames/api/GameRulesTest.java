package io.github.landrcy.minigames.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameRulesTest {

    @Test
    void lobbySafePresetDisablesAllDestructiveInteractions() {
        GameRules rules = GameRules.LOBBY_SAFE;
        assertFalse(rules.allowPvp());
        assertFalse(rules.allowDamage());
        assertFalse(rules.allowBlockBreak());
        assertFalse(rules.allowBlockPlace());
        assertFalse(rules.allowHunger());
        assertTrue(rules.keepInventoryOnDeath());
    }

    @Test
    void toBuilderCreatesModifiedCopyWithoutMutatingOriginal() {
        GameRules base = GameRules.PVP_ARENA;
        GameRules modified = base.toBuilder().allowPvp(false).allowBlockBreak(true).build();

        assertTrue(base.allowPvp());
        assertFalse(base.allowBlockBreak());
        assertFalse(modified.allowPvp());
        assertTrue(modified.allowBlockBreak());
    }

    @Test
    void gameStateJoinableAndRunningSemantics() {
        assertTrue(GameState.WAITING.isJoinable());
        assertTrue(GameState.STARTING.isJoinable());
        assertFalse(GameState.ACTIVE.isJoinable());
        assertFalse(GameState.ENDING.isJoinable());
        assertFalse(GameState.RESETTING.isJoinable());

        assertFalse(GameState.WAITING.isRunning());
        assertTrue(GameState.STARTING.isRunning());
        assertTrue(GameState.ACTIVE.isRunning());
        assertTrue(GameState.ENDING.isRunning());
    }
}
