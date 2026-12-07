package io.github.landrcy.finlandia.hub;

import io.github.landrcy.finlandia.realmaps.RealMapSpec;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArcadeRegistrationTest {

    @Test
    void registersBedWarsAndAllFourRealImportedMaps() {
        FinlandiaArcadeManager arcade = new FinlandiaArcadeManager();
        Set<String> ids = arcade.getGameIds();

        assertEquals(5, ids.size());
        assertTrue(ids.contains("bedwars"));
        assertTrue(ids.contains("makerswars"));
        assertTrue(ids.contains("arbalist"));
        assertTrue(ids.contains("islandfall"));
        assertTrue(ids.contains("beaconators"));

        // Backwards-compatible alias for Island Fall
        assertTrue(arcade.getGame("tntfall").isPresent());
        assertEquals("islandfall", arcade.getGame("tntfall").orElseThrow().id());
    }

    @Test
    void allRealMapSpecsHaveDistinctDimensionsAndTags() {
        assertEquals(4, RealMapSpec.ALL.size());
        long distinctDims = RealMapSpec.ALL.stream().map(s -> s.dimension().identifier()).distinct().count();
        long distinctTags = RealMapSpec.ALL.stream().map(RealMapSpec::playerTag).distinct().count();
        assertEquals(4, distinctDims);
        assertEquals(4, distinctTags);

        for (RealMapSpec spec : RealMapSpec.ALL) {
            assertTrue(spec.minForcedChunkX() <= spec.maxForcedChunkX(), spec.id() + " invalid forced chunk X range");
            assertTrue(spec.minForcedChunkZ() <= spec.maxForcedChunkZ(), spec.id() + " invalid forced chunk Z range");
        }
        assertTrue(RealMapSpec.ARBALIST.hasMapsData());
        assertTrue(RealMapSpec.ISLAND_FALL.hasMapsData());
    }
}
