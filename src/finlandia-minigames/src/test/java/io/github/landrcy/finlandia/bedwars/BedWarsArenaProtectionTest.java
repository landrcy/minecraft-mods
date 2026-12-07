package io.github.landrcy.finlandia.bedwars;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BedWarsArenaProtectionTest {

    private static BedWarsArena sampleArena() {
        BlockPos center = new BlockPos(0, 120, 0);
        Map<BedWarsTeamColor, BedWarsArena.TeamBase> bases = new EnumMap<>(BedWarsTeamColor.class);
        bases.put(BedWarsTeamColor.RED, new BedWarsArena.TeamBase(
                BedWarsTeamColor.RED,
                new BlockPos(0, 120, -40),
                new Vec3(0.5, 121.0, -42.5),
                0.0f,
                new Vec3(0.5, 121.15, -45.5),
                new BlockPos(0, 121, -36),
                new BlockPos(0, 121, -35),
                Direction.SOUTH,
                new Vec3(-3.5, 121.0, -41.5),
                -90.0f,
                new Vec3(4.5, 121.0, -41.5),
                90.0f
        ));
        return new BedWarsArena(
                "stone_arena",
                null,
                center,
                new Vec3(0.5, 155.0, 0.5),
                bases,
                List.of(new BlockPos(27, 120, -27)),
                List.of(new BlockPos(0, 120, -5))
        );
    }

    @Test
    void deniesBlockPlacementInSpawnZoneAndNearVillagersAndGenerators() {
        BedWarsArena arena = sampleArena();

        assertTrue(arena.getPlacementDenialReason(new BlockPos(0, 121, -42)).isPresent(),
                "Spawn zone should block placement");
        assertTrue(arena.getPlacementDenialReason(new BlockPos(-4, 121, -41)).isPresent(),
                "Near Item Shop villager should block placement");
        assertTrue(arena.getPlacementDenialReason(new BlockPos(5, 121, -41)).isPresent(),
                "Near Upgrade Shop villager should block placement");
        assertTrue(arena.getPlacementDenialReason(new BlockPos(27, 121, -27)).isPresent(),
                "Near Diamond Generator should block placement");
        assertTrue(arena.getPlacementDenialReason(new BlockPos(0, 121, -5)).isPresent(),
                "Near Emerald Generator should block placement");
    }

    @Test
    void allowsBlockPlacementOnBridgesAndBedDefenses() {
        BedWarsArena arena = sampleArena();

        // Bridging between Red island and Mid
        assertTrue(arena.getPlacementDenialReason(new BlockPos(0, 120, -20)).isEmpty());
        // Placing wool defense right beside the Red bed (away from spawn & villagers)
        assertTrue(arena.getPlacementDenialReason(new BlockPos(0, 122, -35)).isEmpty());
    }

    @Test
    void identifiesBedOwnerOnBothFootAndHead() {
        BedWarsArena arena = sampleArena();
        assertEquals(BedWarsTeamColor.RED, arena.getBedOwnerAt(new BlockPos(0, 121, -36)).orElseThrow());
        assertEquals(BedWarsTeamColor.RED, arena.getBedOwnerAt(new BlockPos(0, 121, -35)).orElseThrow());
        assertTrue(arena.getBedOwnerAt(new BlockPos(0, 121, -20)).isEmpty());
    }

    @Test
    void surroundsArenaWithNothingBlockBorderAndDeniesPlacementOnBorder() {
        BedWarsArena arena = sampleArena();

        // All 6 faces of the Nothing Block shell are detected and deny block placement
        BlockPos[] borderSamples = {
                new BlockPos(arena.getBorderMinX(), 120, 0),
                new BlockPos(arena.getBorderMaxX(), 120, 0),
                new BlockPos(0, arena.getBorderMinY(), 0),
                new BlockPos(0, arena.getBorderMaxY(), 0),
                new BlockPos(0, 120, arena.getBorderMinZ()),
                new BlockPos(0, 120, arena.getBorderMaxZ())
        };
        for (BlockPos borderPos : borderSamples) {
            assertTrue(arena.isOnNothingBorder(borderPos), "Expected border shell at " + borderPos);
            assertFalse(arena.isInsideNothingBorder(borderPos), "Border shell is not strictly inside at " + borderPos);
            assertTrue(arena.getPlacementDenialReason(borderPos).isPresent(), "Must deny building on Nothing Block border");
        }

        // Mid, outer team island back wall, and overhead waiting lobby are strictly inside the Nothing Block box
        assertTrue(arena.isInsideNothingBorder(new BlockPos(0, 120, 0)));
        assertTrue(arena.isInsideNothingBorder(new BlockPos(0, 124, -47)));
        assertTrue(arena.isInsideNothingBorder(new BlockPos(0, 120 + BedWarsArena.LOBBY_OFFSET_Y + 3, 0)));

        // Outside the Nothing Block box is also denied
        BlockPos outside = new BlockPos(arena.getBorderMaxX() + 1, 120, 0);
        assertFalse(arena.isOnNothingBorder(outside));
        assertFalse(arena.isInsideNothingBorder(outside));
        assertTrue(arena.getPlacementDenialReason(outside).isPresent());
    }
}
