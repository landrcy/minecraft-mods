package io.github.landrcy.finlandia.bedwars;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Spatial geometry, spawns, beds, villagers, generators, and Hypixel-style protection zones
 * for a BedWars arena.
 */
public final class BedWarsArena {

    public static final int ISLAND_DISTANCE = 40;
    public static final int DIAMOND_DISTANCE = 27;
    public static final int BORDER_RADIUS = 56;
    public static final int BORDER_MIN_Y_OFFSET = -22;
    public static final int BORDER_MAX_Y_OFFSET = 44;
    public static final int MAX_BUILD_RADIUS = 54;
    public static final int MIN_BUILD_OFFSET_Y = -12;
    public static final int MAX_BUILD_OFFSET_Y = 28;
    public static final int VOID_OFFSET_Y = -22;
    public static final int LOBBY_OFFSET_Y = 34;

    public static final double SPAWN_PROTECT_RADIUS_SQ = 4.5 * 4.5;
    public static final double FORGE_PROTECT_RADIUS_SQ = 3.5 * 3.5;
    public static final double VILLAGER_PROTECT_RADIUS_SQ = 3.5 * 3.5;
    public static final double GEN_PROTECT_RADIUS_SQ = 2.8 * 2.8;

    public record TeamBase(
            BedWarsTeamColor color,
            BlockPos islandCenter,
            Vec3 spawnPos,
            float spawnYaw,
            Vec3 forgePos,
            BlockPos bedFootPos,
            BlockPos bedHeadPos,
            Direction bedFacing,
            Vec3 itemShopPos,
            float itemShopYaw,
            Vec3 upgradeShopPos,
            float upgradeShopYaw
    ) {}

    private final String name;
    private final ResourceKey<Level> dimension;
    private final BlockPos center;
    private final Vec3 lobbySpawn;
    private final Map<BedWarsTeamColor, TeamBase> bases;
    private final List<BlockPos> diamondGenerators;
    private final List<BlockPos> emeraldGenerators;
    private final Set<BlockPos> playerPlacedBlocks = new HashSet<>();

    public BedWarsArena(
            String name,
            ResourceKey<Level> dimension,
            BlockPos center,
            Vec3 lobbySpawn,
            Map<BedWarsTeamColor, TeamBase> bases,
            List<BlockPos> diamondGenerators,
            List<BlockPos> emeraldGenerators
    ) {
        this.name = name;
        this.dimension = dimension;
        this.center = center.immutable();
        this.lobbySpawn = lobbySpawn;
        this.bases = new EnumMap<>(bases);
        this.diamondGenerators = List.copyOf(diamondGenerators);
        this.emeraldGenerators = List.copyOf(emeraldGenerators);
    }

    public String getName() {
        return name;
    }

    public ResourceKey<Level> getDimension() {
        return dimension;
    }

    public BlockPos getCenter() {
        return center;
    }

    public Vec3 getLobbySpawn() {
        return lobbySpawn;
    }

    public int getVoidY() {
        return center.getY() + VOID_OFFSET_Y;
    }

    public int getBorderMinX() {
        return center.getX() - BORDER_RADIUS;
    }

    public int getBorderMaxX() {
        return center.getX() + BORDER_RADIUS;
    }

    public int getBorderMinY() {
        return center.getY() + BORDER_MIN_Y_OFFSET;
    }

    public int getBorderMaxY() {
        return center.getY() + BORDER_MAX_Y_OFFSET;
    }

    public int getBorderMinZ() {
        return center.getZ() - BORDER_RADIUS;
    }

    public int getBorderMaxZ() {
        return center.getZ() + BORDER_RADIUS;
    }

    /** Returns true if {@code pos} lies on the hollow 6-sided Nothing Block border shell. */
    public boolean isOnNothingBorder(BlockPos pos) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        int minX = getBorderMinX(), maxX = getBorderMaxX();
        int minY = getBorderMinY(), maxY = getBorderMaxY();
        int minZ = getBorderMinZ(), maxZ = getBorderMaxZ();
        if (x < minX || x > maxX || y < minY || y > maxY || z < minZ || z > maxZ) {
            return false;
        }
        return x == minX || x == maxX || y == minY || y == maxY || z == minZ || z == maxZ;
    }

    /** Returns true if {@code pos} is strictly inside the Nothing Block border box. */
    public boolean isInsideNothingBorder(BlockPos pos) {
        return pos.getX() > getBorderMinX() && pos.getX() < getBorderMaxX()
                && pos.getY() > getBorderMinY() && pos.getY() < getBorderMaxY()
                && pos.getZ() > getBorderMinZ() && pos.getZ() < getBorderMaxZ();
    }

    public int getMinBuildY() {
        return center.getY() + MIN_BUILD_OFFSET_Y;
    }

    public int getMaxBuildY() {
        return center.getY() + MAX_BUILD_OFFSET_Y;
    }

    public TeamBase getBase(BedWarsTeamColor color) {
        return bases.get(color);
    }

    public Map<BedWarsTeamColor, TeamBase> getBases() {
        return Collections.unmodifiableMap(bases);
    }

    public List<BlockPos> getDiamondGenerators() {
        return diamondGenerators;
    }

    public List<BlockPos> getEmeraldGenerators() {
        return emeraldGenerators;
    }

    public Set<BlockPos> getPlayerPlacedBlocks() {
        return playerPlacedBlocks;
    }

    public void markPlayerPlaced(BlockPos pos) {
        playerPlacedBlocks.add(pos.immutable());
    }

    public boolean isPlayerPlaced(BlockPos pos) {
        return playerPlacedBlocks.contains(pos);
    }

    public void unmarkPlayerPlaced(BlockPos pos) {
        playerPlacedBlocks.remove(pos);
    }

    public void clearPlayerPlacedTracking() {
        playerPlacedBlocks.clear();
    }

    /**
     * Checks if the block coordinate belongs to any team's bed (head or foot).
     */
    public Optional<BedWarsTeamColor> getBedOwnerAt(BlockPos pos) {
        for (TeamBase base : bases.values()) {
            if (base.bedFootPos().equals(pos) || base.bedHeadPos().equals(pos)) {
                return Optional.of(base.color());
            }
        }
        return Optional.empty();
    }

    /**
     * Returns a non-empty denial reason if placing a block at {@code pos} violates
     * Hypixel-style BedWars protection rules (Nothing Block border, spawn zone, near villagers,
     * near generators, or out of vertical/horizontal arena bounds).
     */
    public Optional<String> getPlacementDenialReason(BlockPos pos) {
        if (isOnNothingBorder(pos) || !isInsideNothingBorder(pos)) {
            return Optional.of("You can't place blocks on or outside the Nothing Block border!");
        }
        if (pos.getY() < getMinBuildY() || pos.getY() > getMaxBuildY()) {
            return Optional.of("Build height limit reached!");
        }
        int dx = Math.abs(pos.getX() - center.getX());
        int dz = Math.abs(pos.getZ() - center.getZ());
        if (dx > MAX_BUILD_RADIUS || dz > MAX_BUILD_RADIUS) {
            return Optional.of("You cannot build outside the arena!");
        }

        Vec3 p = Vec3.atCenterOf(pos);
        for (TeamBase base : bases.values()) {
            if (horizontalAndVerticalWithin(p, base.spawnPos(), SPAWN_PROTECT_RADIUS_SQ, 4.5)) {
                return Optional.of("You can't place blocks in spawn zones!");
            }
            if (horizontalAndVerticalWithin(p, base.forgePos(), FORGE_PROTECT_RADIUS_SQ, 4.0)) {
                return Optional.of("You can't place blocks on a team generator!");
            }
            if (horizontalAndVerticalWithin(p, base.itemShopPos(), VILLAGER_PROTECT_RADIUS_SQ, 4.0)
                    || horizontalAndVerticalWithin(p, base.upgradeShopPos(), VILLAGER_PROTECT_RADIUS_SQ, 4.0)) {
                return Optional.of("You can't place blocks near shop villagers!");
            }
        }
        for (BlockPos dGen : diamondGenerators) {
            if (horizontalAndVerticalWithin(p, Vec3.atCenterOf(dGen.above()), GEN_PROTECT_RADIUS_SQ, 4.0)) {
                return Optional.of("You can't place blocks near a Diamond Generator!");
            }
        }
        for (BlockPos eGen : emeraldGenerators) {
            if (horizontalAndVerticalWithin(p, Vec3.atCenterOf(eGen.above()), GEN_PROTECT_RADIUS_SQ, 4.0)) {
                return Optional.of("You can't place blocks near an Emerald Generator!");
            }
        }
        return Optional.empty();
    }

    private static boolean horizontalAndVerticalWithin(Vec3 a, Vec3 b, double horizSq, double maxDy) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        double dy = Math.abs(a.y - b.y);
        return (dx * dx + dz * dz) <= horizSq && dy <= maxDy;
    }
}
