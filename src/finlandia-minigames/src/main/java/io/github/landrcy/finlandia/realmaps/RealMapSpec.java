package io.github.landrcy.finlandia.realmaps;

import io.github.landrcy.finlandia.core.FinlandiaWorlds;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Supplier;

/**
 * Immutable descriptor for an authentic, community-created Minecraft minigame map
 * bundled inside {@code finlandia-minigames} and mounted into its own custom dimension.
 */
public record RealMapSpec(
        String id,
        String resourceKey,
        String displayName,
        String authorBadge,
        String shortDescription,
        List<String> menuLore,
        Supplier<Item> menuIconSupplier,
        ResourceKey<Level> dimension,
        String playerTag,
        Vec3 spawnPos,
        float spawnYaw,
        float spawnPitch,
        GameType defaultGameMode,
        Identifier initFunction,
        Identifier tickFunction,
        Identifier joinFunction,
        boolean hasMapsData,
        boolean hasCommandStorage,
        int minForcedChunkX,
        int minForcedChunkZ,
        int maxForcedChunkX,
        int maxForcedChunkZ
) {
    public Item menuIcon() {
        return menuIconSupplier.get();
    }

    public static final RealMapSpec MAKERS_WARS = new RealMapSpec(
            "makerswars",
            "makers_wars",
            "Makers Wars II",
            "MineMakers Team v2.4.0",
            "Real MineMakers map! Shop, kit up & battle across 9 arenas.",
            List.of(
                    "Official MineMakers Team map (v2.4.0)",
                    "8 teams, full Market phase & custom Hazards",
                    "9 real arenas: Canyon, Desert, End, Inferno & more"
            ),
            () -> Items.DIAMOND_SWORD,
            FinlandiaWorlds.MAKERS_WARS_DIMENSION,
            "finlandia_mw",
            new Vec3(997.5, 33.5, 976.5),
            0.0f,
            32.0f,
            GameType.ADVENTURE,
            Identifier.fromNamespaceAndPath("mw", "load"),
            Identifier.fromNamespaceAndPath("mw", "tick"),
            Identifier.fromNamespaceAndPath("mw", "event/player_joined"),
            false,
            false,
            0, 0, 0, 0
    );

    public static final RealMapSpec ARBALIST = new RealMapSpec(
            "arbalist",
            "arbalist",
            "Dungeon of the Arbalist",
            "Command Realm v1.1.4",
            "Real Command Realm roguelite crossbow dungeon!",
            List.of(
                    "Official Command Realm map (v1.1.4)",
                    "Procedural dungeon rooms, shops & boss fights",
                    "Custom crossbows, upgrades, journal & cosmetics"
            ),
            () -> Items.CROSSBOW,
            FinlandiaWorlds.ARBALIST_DIMENSION,
            "finlandia_arbalist",
            new Vec3(7.5, 91.0, 22.5),
            45.0f,
            0.0f,
            GameType.ADVENTURE,
            null,
            Identifier.fromNamespaceAndPath("general", "main"),
            Identifier.fromNamespaceAndPath("general", "join_game"),
            true,
            true,
            0, 0, 0, 0
    );

    public static final RealMapSpec ISLAND_FALL = new RealMapSpec(
            "islandfall",
            "island_fall",
            "Island Fall",
            "The Minermen (Realms)",
            "Real Minecraft Realms sky-island survival battle!",
            List.of(
                    "Official Minermen Team Realms map",
                    "Custom loot chests, explosive & lightning arrows",
                    "Multiple sky maps, elytra toggle & shrinking border"
            ),
            () -> Items.TNT,
            FinlandiaWorlds.ISLAND_FALL_DIMENSION,
            "finlandia_island_fall",
            new Vec3(8.5, 4.0, 8.5),
            0.0f,
            0.0f,
            GameType.ADVENTURE,
            null,
            Identifier.fromNamespaceAndPath("island_fall", "tick"),
            Identifier.fromNamespaceAndPath("island_fall", "intro"),
            true,
            false,
            -2, -2, 2, 2
    );

    public static final RealMapSpec BEACONATORS = new RealMapSpec(
            "beaconators",
            "beaconators",
            "Beaconators",
            "Jbip / MineMakers v0.8a",
            "Real classic Strikers vs Defenders 3-Beacon assault map!",
            List.of(
                    "Official Jbip / MineMakers classic map (ported to 26.3)",
                    "Strikers destroy 3 Beacons; Defenders guard 25m",
                    "Coin shop, grappling hook, spells & Diamond Mystery"
            ),
            () -> Items.BEACON,
            FinlandiaWorlds.BEACONATORS_DIMENSION,
            "finlandia_beaconators",
            new Vec3(-83.5, 65.0, 2.5),
            -90.0f,
            0.0f,
            GameType.ADVENTURE,
            null,
            null,
            null,
            true,
            false,
            -4, -4, 2, 3
    );

    public static final List<RealMapSpec> ALL = List.of(
            MAKERS_WARS,
            ARBALIST,
            ISLAND_FALL,
            BEACONATORS
    );
}
