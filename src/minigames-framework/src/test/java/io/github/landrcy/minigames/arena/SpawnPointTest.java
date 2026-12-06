package io.github.landrcy.minigames.arena;

import org.bukkit.configuration.MemoryConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnPointTest {

    @Test
    void roundTripsThroughYamlConfigurationSection() {
        SpawnPoint original = new SpawnPoint("minigames_world", 12.5, 65.0, -34.25, 90.0f, -15.5f);
        MemoryConfiguration config = new MemoryConfiguration();
        original.saveTo(config.createSection("spawn"));

        Optional<SpawnPoint> loaded = SpawnPoint.loadFrom(config.getConfigurationSection("spawn"));
        assertTrue(loaded.isPresent());
        assertEquals(original, loaded.get());
    }

    @Test
    void arenaRecomputesBoundsFromTwoCorners() {
        Arena arena = new Arena("spleef_1", "template", "world", 2, 8);
        arena.setCorner1(new SpawnPoint("world", 10.7, 80.2, -4.1, 0, 0));
        arena.setCorner2(new SpawnPoint("world", -2.3, 64.0, 12.9, 0, 0));

        assertTrue(arena.getBounds().isPresent());
        ArenaBounds bounds = arena.getBounds().get();
        assertEquals(-3, bounds.minX());
        assertEquals(10, bounds.maxX());
        assertEquals(64, bounds.minY());
        assertEquals(80, bounds.maxY());
        assertEquals(-5, bounds.minZ());
        assertEquals(12, bounds.maxZ());
    }
}
