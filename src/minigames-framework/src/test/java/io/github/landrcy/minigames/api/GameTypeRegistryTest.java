package io.github.landrcy.minigames.api;

import io.github.landrcy.minigames.arena.Arena;
import io.github.landrcy.minigames.games.TemplateMinigame;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameTypeRegistryTest {

    @Test
    void registersAndInstantiatesMinigamesCaseInsensitively() {
        GameTypeRegistry registry = new GameTypeRegistry();
        registry.register(TemplateMinigame.DEFINITION, TemplateMinigame::new);

        assertTrue(registry.isRegistered("TEMPLATE"));
        assertEquals(1, registry.size());

        Arena arena = new Arena("test_arena", "template", "world", 1, 8);
        Minigame instance = registry.createInstance("Template", arena);
        assertInstanceOf(TemplateMinigame.class, instance);
        assertEquals("template", instance.getDefinition().id());
    }

    @Test
    void rejectsDuplicateGameTypeIds() {
        GameTypeRegistry registry = new GameTypeRegistry();
        registry.register(TemplateMinigame.DEFINITION, TemplateMinigame::new);
        assertThrows(IllegalStateException.class,
                () -> registry.register(TemplateMinigame.DEFINITION, TemplateMinigame::new));
    }

    @Test
    void rejectsUnknownGameTypeOnInstantiate() {
        GameTypeRegistry registry = new GameTypeRegistry();
        Arena arena = new Arena("test_arena", "missing", "world", 2, 8);
        assertThrows(IllegalArgumentException.class,
                () -> registry.createInstance("missing", arena));
    }
}
