package io.github.landrcy.finlandia.core;

import io.github.landrcy.finlandia.FinlandiaMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Resolves the dedicated pure-void Finlandia dimensions:
 * <ul>
 *   <li>{@code finlandia:void_arena} — Sky Hub &amp; custom Void Bed Wars</li>
 *   <li>{@code finlandia:makers_wars} — Real official Makers Wars II (MineMakers v2.4.0)</li>
 *   <li>{@code finlandia:arbalist} — Real official Dungeon of the Arbalist (Command Realm v1.1.4)</li>
 *   <li>{@code finlandia:island_fall} — Real official Island Fall (The Minermen Realms map)</li>
 *   <li>{@code finlandia:beaconators} — Real official Beaconators (Jbip / MineMakers)</li>
 * </ul>
 */
public final class FinlandiaWorlds {

    public static final ResourceKey<Level> VOID_DIMENSION =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("finlandia", "void_arena"));

    public static final ResourceKey<Level> MAKERS_WARS_DIMENSION =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("finlandia", "makers_wars"));

    public static final ResourceKey<Level> ARBALIST_DIMENSION =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("finlandia", "arbalist"));

    public static final ResourceKey<Level> ISLAND_FALL_DIMENSION =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("finlandia", "island_fall"));

    public static final ResourceKey<Level> BEACONATORS_DIMENSION =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("finlandia", "beaconators"));

    public static final BlockPos HUB_CENTER = new BlockPos(0, 100, 0);
    public static final BlockPos BEDWARS_CENTER = new BlockPos(1000, 100, 0);

    private FinlandiaWorlds() {}

    public static ServerLevel getVoidLevel(MinecraftServer server) {
        return getDimensionLevel(server, VOID_DIMENSION);
    }

    public static ServerLevel getDimensionLevel(MinecraftServer server, ResourceKey<Level> key) {
        ServerLevel level = server.getLevel(key);
        if (level != null) {
            return level;
        }
        FinlandiaMod.LOGGER.warn("Dimension {} not found in this save; falling back to overworld.", key.identifier());
        return server.overworld();
    }

    public static boolean isVoidDimensionActive(MinecraftServer server) {
        return server.getLevel(VOID_DIMENSION) != null;
    }
}
