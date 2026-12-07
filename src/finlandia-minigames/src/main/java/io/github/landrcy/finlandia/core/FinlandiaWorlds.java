package io.github.landrcy.finlandia.core;

import io.github.landrcy.finlandia.FinlandiaMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Resolves the dedicated pure-void arena dimension ({@code finlandia:void_arena})
 * and manages non-overlapping arena coordinates inside it.
 */
public final class FinlandiaWorlds {

    public static final ResourceKey<Level> VOID_DIMENSION =
            ResourceKey.create(Registries.DIMENSION, FinlandiaMod.id("void_arena"));

    // Spaced-out coordinates inside the pure void dimension (1000 blocks apart so games never overlap!)
    public static final BlockPos HUB_CENTER = new BlockPos(0, 100, 0);
    public static final BlockPos BEDWARS_CENTER = new BlockPos(1000, 100, 0);
    public static final BlockPos ARBALIST_CENTER = new BlockPos(2000, 100, 0);
    public static final BlockPos MAKERS_WARS_CENTER = new BlockPos(3000, 100, 0);
    public static final BlockPos TNT_FALL_CENTER = new BlockPos(4000, 100, 0);
    public static final BlockPos BEACONATORS_CENTER = new BlockPos(5000, 100, 0);
    public static final BlockPos MISSILE_WARS_CENTER = new BlockPos(6000, 100, 0);
    public static final BlockPos SPLEEF_CENTER = new BlockPos(7000, 100, 0);

    private FinlandiaWorlds() {}

    /**
     * Returns the {@code finlandia:void_arena} pure-void {@link ServerLevel}.
     * Falls back to Overworld only if loaded inside a legacy save without the dimension registered.
     */
    public static ServerLevel getVoidLevel(MinecraftServer server) {
        ServerLevel voidLevel = server.getLevel(VOID_DIMENSION);
        if (voidLevel != null) {
            return voidLevel;
        }
        FinlandiaMod.LOGGER.warn("Dimension finlandia:void_arena not found in this save; falling back to overworld.");
        return server.overworld();
    }

    public static boolean isVoidDimensionActive(MinecraftServer server) {
        return server.getLevel(VOID_DIMENSION) != null;
    }
}
