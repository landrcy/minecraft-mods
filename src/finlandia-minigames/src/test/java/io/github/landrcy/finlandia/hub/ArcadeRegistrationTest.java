package io.github.landrcy.finlandia.hub;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArcadeRegistrationTest {

    @Test
    void registersAllSevenFinlandiaAndRealmsMinigames() {
        FinlandiaArcadeManager arcade = new FinlandiaArcadeManager();
        Set<String> ids = arcade.getGameIds();

        assertEquals(7, ids.size());
        assertTrue(ids.contains("bedwars"));
        assertTrue(ids.contains("arbalist"));
        assertTrue(ids.contains("makerswars"));
        assertTrue(ids.contains("tntfall"));
        assertTrue(ids.contains("beaconators"));
        assertTrue(ids.contains("missilewars"));
        assertTrue(ids.contains("spleef"));
    }
}
