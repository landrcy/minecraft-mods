package io.github.landrcy.minigames.arena;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArenaBoundsTest {

    @Test
    void normalizesInvertedCornerCoordinates() {
        ArenaBounds bounds = new ArenaBounds("world", 10, 70, 20, -5, 60, 5);
        assertEquals(-5, bounds.minX());
        assertEquals(10, bounds.maxX());
        assertEquals(60, bounds.minY());
        assertEquals(70, bounds.maxY());
        assertEquals(5, bounds.minZ());
        assertEquals(20, bounds.maxZ());
    }

    @Test
    void checksBlockContainmentAndWorldMatch() {
        ArenaBounds bounds = new ArenaBounds("arena_world", 0, 64, 0, 10, 74, 10);
        assertTrue(bounds.containsBlock("arena_world", 0, 64, 0));
        assertTrue(bounds.containsBlock("arena_world", 5, 70, 5));
        assertTrue(bounds.containsBlock("arena_world", 10, 74, 10));
        assertFalse(bounds.containsBlock("arena_world", 11, 70, 5));
        assertFalse(bounds.containsBlock("other_world", 5, 70, 5));
    }

    @Test
    void computesInclusiveVolume() {
        ArenaBounds singleBlock = new ArenaBounds("world", 4, 64, 4, 4, 64, 4);
        assertEquals(1L, singleBlock.volume());

        ArenaBounds box = new ArenaBounds("world", 0, 0, 0, 9, 9, 9);
        assertEquals(1000L, box.volume());
    }
}
