package io.github.landrcy.finlandia.bedwars;

import io.github.landrcy.finlandia.block.FinlandiaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Procedurally constructs a clean, bare-bones geometric stone BedWars arena suspended inside a
 * hollow {@link io.github.landrcy.finlandia.block.NothingBlock} border shell in strict 3-step order:
 * <ol>
 *     <li>Remove ALL blocks strictly inside the Nothing Block boundary</li>
 *     <li>Place the 6-sided hollow Nothing Block border surrounding the arena</li>
 *     <li>Construct the BedWars map (Mid, 4 Diamond Islands, 4 Team Islands, Beds &amp; Waiting Lobby)</li>
 * </ol>
 */
public final class BedWarsMapBuilder {

    private static final int FAST_PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private BedWarsMapBuilder() {}

    /**
     * Builds the full stone-shape BedWars arena at {@code center} using the strict 3-step sequence:
     * clear interior -> place Nothing Block border shell -> build BedWars map.
     */
    public static BedWarsArena buildArena(ServerLevel level, String name, BlockPos center) {
        // STEP 1: Remove ALL blocks inside of the Nothing Block box first!
        clearInteriorInsideBorder(level, center);

        // STEP 2: Add the complete hollow Nothing Block border shell surrounding the BedWars map!
        buildNothingBlockBorder(level, center);

        // STEP 3: Build the BedWars map (Mid Island, 4 Diamond Islands, 4 Team Islands, Waiting Lobby)!
        List<BlockPos> emeraldGens = buildMidIsland(level, center);
        List<BlockPos> diamondGens = buildDiamondIslands(level, center);

        Map<BedWarsTeamColor, BedWarsArena.TeamBase> bases = new EnumMap<>(BedWarsTeamColor.class);
        for (BedWarsTeamColor team : BedWarsTeamColor.values()) {
            BedWarsArena.TeamBase base = buildTeamIsland(level, center, team);
            bases.put(team, base);
        }

        buildWaitingLobby(level, center);

        Vec3 lobbySpawn = new Vec3(
                center.getX() + 0.5,
                center.getY() + BedWarsArena.LOBBY_OFFSET_Y + 1.0,
                center.getZ() + 0.5
        );

        return new BedWarsArena(
                name,
                level.dimension(),
                center,
                lobbySpawn,
                bases,
                diamondGens,
                emeraldGens
        );
    }

    public static void buildWaitingLobby(ServerLevel level, BlockPos center) {
        int baseY = center.getY() + BedWarsArena.LOBBY_OFFSET_Y;
        int radius = 6;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                boolean border = Math.abs(dx) == radius || Math.abs(dz) == radius;
                BlockPos floorPos = new BlockPos(center.getX() + dx, baseY, center.getZ() + dz);
                level.setBlock(
                        floorPos,
                        (border ? Blocks.SMOOTH_STONE : Blocks.STAINED_GLASS.white()).defaultBlockState(),
                        Block.UPDATE_CLIENTS
                );
                if (border) {
                    for (int dy = 1; dy <= 3; dy++) {
                        level.setBlock(
                                floorPos.above(dy),
                                (dy == 1 ? Blocks.STONE_BRICKS : Blocks.STAINED_GLASS.lightGray()).defaultBlockState(),
                                Block.UPDATE_CLIENTS
                        );
                    }
                } else {
                    for (int dy = 1; dy <= 4; dy++) {
                        level.setBlock(floorPos.above(dy), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    public static void clearWaitingLobby(ServerLevel level, BlockPos center) {
        int baseY = center.getY() + BedWarsArena.LOBBY_OFFSET_Y;
        int radius = 6;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = 0; dy <= 4; dy++) {
                    level.setBlock(
                            new BlockPos(center.getX() + dx, baseY + dy, center.getZ() + dz),
                            Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS
                    );
                }
            }
        }
    }

    /**
     * Removes all blocks placed by players during the match, repairs the Nothing Block shell if needed,
     * restores all 4 team beds, and rebuilds the Waiting Lobby.
     */
    public static void resetArenaBlocks(ServerLevel level, BedWarsArena arena) {
        for (BlockPos pos : arena.getPlayerPlacedBlocks()) {
            if (!arena.isOnNothingBorder(pos)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        arena.clearPlayerPlacedTracking();
        restoreBeds(level, arena);
        buildWaitingLobby(level, arena.getCenter());
    }

    public static void restoreBeds(ServerLevel level, BedWarsArena arena) {
        for (BedWarsArena.TeamBase base : arena.getBases().values()) {
            placeBed(level, base.bedFootPos(), base.bedHeadPos(), base.bedFacing(), base.color().getBedBlock());
        }
    }

    /**
     * STEP 1: Removes every non-air block strictly inside the Nothing Block boundary box.
     */
    private static void clearInteriorInsideBorder(ServerLevel level, BlockPos center) {
        int r = BedWarsArena.BORDER_RADIUS;
        int minX = center.getX() - r + 1;
        int maxX = center.getX() + r - 1;
        int minY = center.getY() + BedWarsArena.BORDER_MIN_Y_OFFSET + 1;
        int maxY = center.getY() + BedWarsArena.BORDER_MAX_Y_OFFSET - 1;
        int minZ = center.getZ() - r + 1;
        int maxZ = center.getZ() + r - 1;
        clearBox(level, minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * STEP 2: Places the 6-sided hollow {@link io.github.landrcy.finlandia.block.NothingBlock} shell
     * surrounding the entire BedWars map (bottom void floor, 4 side walls, top ceiling).
     */
    public static void buildNothingBlockBorder(ServerLevel level, BlockPos center) {
        if (FinlandiaBlocks.NOTHING_BLOCK == null) {
            return;
        }
        BlockState nothing = FinlandiaBlocks.NOTHING_BLOCK.defaultBlockState();
        int r = BedWarsArena.BORDER_RADIUS;
        int minX = center.getX() - r;
        int maxX = center.getX() + r;
        int minY = center.getY() + BedWarsArena.BORDER_MIN_Y_OFFSET;
        int maxY = center.getY() + BedWarsArena.BORDER_MAX_Y_OFFSET;
        int minZ = center.getZ() - r;
        int maxZ = center.getZ() + r;

        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();

        // Bottom floor (y = minY) & Top ceiling (y = maxY)
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                m.set(x, minY, z);
                if (!level.getBlockState(m).is(FinlandiaBlocks.NOTHING_BLOCK)) {
                    level.setBlock(m, nothing, FAST_PLACE_FLAGS);
                }
                m.set(x, maxY, z);
                if (!level.getBlockState(m).is(FinlandiaBlocks.NOTHING_BLOCK)) {
                    level.setBlock(m, nothing, FAST_PLACE_FLAGS);
                }
            }
        }

        // North wall (z = minZ) & South wall (z = maxZ)
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY + 1; y <= maxY - 1; y++) {
                m.set(x, y, minZ);
                if (!level.getBlockState(m).is(FinlandiaBlocks.NOTHING_BLOCK)) {
                    level.setBlock(m, nothing, FAST_PLACE_FLAGS);
                }
                m.set(x, y, maxZ);
                if (!level.getBlockState(m).is(FinlandiaBlocks.NOTHING_BLOCK)) {
                    level.setBlock(m, nothing, FAST_PLACE_FLAGS);
                }
            }
        }

        // West wall (x = minX) & East wall (x = maxX)
        for (int z = minZ + 1; z <= maxZ - 1; z++) {
            for (int y = minY + 1; y <= maxY - 1; y++) {
                m.set(minX, y, z);
                if (!level.getBlockState(m).is(FinlandiaBlocks.NOTHING_BLOCK)) {
                    level.setBlock(m, nothing, FAST_PLACE_FLAGS);
                }
                m.set(maxX, y, z);
                if (!level.getBlockState(m).is(FinlandiaBlocks.NOTHING_BLOCK)) {
                    level.setBlock(m, nothing, FAST_PLACE_FLAGS);
                }
            }
        }
    }

    private static void clearBox(ServerLevel level, int x1, int y1, int z1, int x2, int y2, int z2) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                for (int y = y1; y <= y2; y++) {
                    m.set(x, y, z);
                    if (!level.getBlockState(m).isAir()) {
                        level.setBlock(m, air, FAST_PLACE_FLAGS);
                    }
                }
            }
        }
    }

    /**
     * Builds the octagonal stone Mid Island with geometric pillars and 2 Emerald Generator pedestals.
     */
    private static List<BlockPos> buildMidIsland(ServerLevel level, BlockPos center) {
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        // Tapered geometric underside (y-5..y-1) + top octagon deck (y)
        for (int dy = -5; dy <= 0; dy++) {
            int radius = 10 + dy; // 5 at bottom, 10 at top
            int chamfer = Math.max(2, radius / 2 + 1);
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int ax = Math.abs(dx);
                    int az = Math.abs(dz);
                    if (ax + az > radius + chamfer) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(cx + dx, cy + dy, cz + dz);
                    Block block;
                    if (dy == 0) {
                        boolean edge = ax == radius || az == radius || (ax + az) == radius + chamfer;
                        boolean innerRing = ax <= 3 && az <= 3;
                        if (edge) {
                            block = Blocks.POLISHED_DEEPSLATE;
                        } else if (innerRing) {
                            block = Blocks.SMOOTH_STONE;
                        } else if ((dx + dz) % 2 == 0) {
                            block = Blocks.STONE_BRICKS;
                        } else {
                            block = Blocks.POLISHED_ANDESITE;
                        }
                    } else if (dy == -1) {
                        block = Blocks.STONE;
                    } else {
                        block = (dy % 2 == 0) ? Blocks.COBBLESTONE : Blocks.DEEPSLATE_BRICKS;
                    }
                    level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }

        // Raised center monument (clean stone steps/shapes)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                    continue;
                }
                level.setBlock(
                        new BlockPos(cx + dx, cy + 1, cz + dz),
                        Blocks.SMOOTH_STONE_SLAB.defaultBlockState(),
                        Block.UPDATE_CLIENTS
                );
            }
        }
        level.setBlock(new BlockPos(cx, cy + 1, cz), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);

        // 4 geometric stone pillars for PvP cover
        int[][] pillarOffsets = {{6, 6}, {6, -6}, {-6, 6}, {-6, -6}};
        for (int[] off : pillarOffsets) {
            BlockPos base = new BlockPos(cx + off[0], cy + 1, cz + off[1]);
            level.setBlock(base, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(base.above(1), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(base.above(2), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(base.above(3), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        // 2 Emerald Generator pedestals (North-South axis on Mid)
        BlockPos emerald1 = new BlockPos(cx, cy, cz - 5);
        BlockPos emerald2 = new BlockPos(cx, cy, cz + 5);
        placeGeneratorPedestal(level, emerald1, Blocks.EMERALD_BLOCK);
        placeGeneratorPedestal(level, emerald2, Blocks.EMERALD_BLOCK);

        return List.of(emerald1, emerald2);
    }

    /**
     * Builds the 4 diagonal stone Diamond Islands with Diamond Block pedestals.
     */
    private static List<BlockPos> buildDiamondIslands(ServerLevel level, BlockPos center) {
        List<BlockPos> gens = new ArrayList<>(4);
        int dd = BedWarsArena.DIAMOND_DISTANCE;
        int[][] offsets = {{dd, -dd}, {dd, dd}, {-dd, dd}, {-dd, -dd}};

        for (int[] off : offsets) {
            BlockPos islandCenter = center.offset(off[0], 0, off[1]);
            int ix = islandCenter.getX();
            int iy = islandCenter.getY();
            int iz = islandCenter.getZ();

            for (int dy = -3; dy <= 0; dy++) {
                int r = 4 + dy;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) > r + 2) {
                            continue;
                        }
                        Block block;
                        if (dy == 0) {
                            boolean edge = Math.abs(dx) == r || Math.abs(dz) == r || (Math.abs(dx) + Math.abs(dz)) == r + 2;
                            block = edge ? Blocks.POLISHED_DEEPSLATE : Blocks.STONE_BRICKS;
                        } else {
                            block = (dy == -1) ? Blocks.STONE : Blocks.COBBLESTONE;
                        }
                        level.setBlock(new BlockPos(ix + dx, iy + dy, iz + dz), block.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }

            // Corner stone mini-posts for visual silhouette
            level.setBlock(islandCenter.offset(3, 1, 0), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(islandCenter.offset(-3, 1, 0), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(islandCenter.offset(0, 1, 3), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(islandCenter.offset(0, 1, -3), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);

            placeGeneratorPedestal(level, islandCenter, Blocks.DIAMOND_BLOCK);
            gens.add(islandCenter);
        }
        return gens;
    }

    private static void placeGeneratorPedestal(ServerLevel level, BlockPos pos, Block coreBlock) {
        level.setBlock(pos, coreBlock.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(pos.north(), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(pos.south(), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(pos.east(), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(pos.west(), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /**
     * Builds a symmetrical geometric stone Team Base Island oriented toward the arena center.
     * Local coordinate frame:
     * <ul>
     *     <li>{@code forward}: direction pointing toward arena center</li>
     *     <li>{@code right}: perpendicular right direction when facing arena center</li>
     * </ul>
     */
    private static BedWarsArena.TeamBase buildTeamIsland(ServerLevel level, BlockPos center, BedWarsTeamColor team) {
        Direction outward = team.getIslandDirection();
        Direction forward = outward.getOpposite(); // Points toward Mid
        Direction right = forward.getClockWise();

        BlockPos islandCenter = center.offset(
                outward.getStepX() * BedWarsArena.ISLAND_DISTANCE,
                0,
                outward.getStepZ() * BedWarsArena.ISLAND_DISTANCE
        );

        // Helper mapping (localRight, localY, localForward) -> world BlockPos
        // Platform: localRight in [-6..6], localForward in [-7..7]
        for (int dy = -5; dy <= 0; dy++) {
            int halfW = Math.max(2, 6 + dy);
            int halfL = Math.max(2, 7 + dy);
            for (int r = -halfW; r <= halfW; r++) {
                for (int f = -halfL; f <= halfL; f++) {
                    // Chamfer corners cleanly for geometric stone shape
                    if (Math.abs(r) == halfW && Math.abs(f) == halfL) {
                        continue;
                    }
                    BlockPos pos = localPos(islandCenter, forward, right, r, dy, f);
                    Block block;
                    if (dy == 0) {
                        boolean border = Math.abs(r) == halfW || Math.abs(f) == halfL;
                        if (border) {
                            block = Blocks.POLISHED_DEEPSLATE;
                        } else if (Math.abs(r) <= 1 && f >= -2 && f <= 2) {
                            block = Blocks.POLISHED_ANDESITE;
                        } else if ((r + f) % 2 == 0) {
                            block = Blocks.STONE_BRICKS;
                        } else {
                            block = Blocks.SMOOTH_STONE;
                        }
                    } else if (dy == -1) {
                        block = Blocks.STONE;
                    } else {
                        block = (dy % 2 == 0) ? Blocks.COBBLESTONE : Blocks.DEEPSLATE_BRICKS;
                    }
                    level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }

        // Back stone shelter wall & Forge Pit (f = -6..-4, r = -2..2)
        for (int r = -3; r <= 3; r++) {
            for (int dy = 1; dy <= 4; dy++) {
                Block wallBlock = (dy == 1 || Math.abs(r) == 3)
                        ? Blocks.STONE_BRICKS
                        : (dy == 4 ? Blocks.POLISHED_DEEPSLATE : Blocks.SMOOTH_STONE);
                level.setBlock(localPos(islandCenter, forward, right, r, dy, -7), wallBlock.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // Team color banner stripe along top of back wall
        for (int r = -2; r <= 2; r++) {
            level.setBlock(localPos(islandCenter, forward, right, r, 4, -6), team.getWoolBlock().defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        // Forge Pit recessed frame (f = -5, r = 0)
        BlockPos forgeBlock = localPos(islandCenter, forward, right, 0, 0, -5);
        level.setBlock(forgeBlock, Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(localPos(islandCenter, forward, right, -1, 0, -5), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(localPos(islandCenter, forward, right, 1, 0, -5), Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);

        // Two Shop Villager Alcoves (Left = Item Shop at r=-5, f=-1; Right = Team Upgrades at r=+5, f=-1)
        buildShopAlcove(level, islandCenter, forward, right, -5, -1, team.getWoolBlock());
        buildShopAlcove(level, islandCenter, forward, right, 5, -1, Blocks.DIAMOND_BLOCK);

        // Front Bed Pedestal (f = +4..+5, r = 0) — bed sits prominently near the front of the island like Hypixel!
        BlockPos bedFootPos = localPos(islandCenter, forward, right, 0, 1, 4);
        BlockPos bedHeadPos = localPos(islandCenter, forward, right, 0, 1, 5);
        level.setBlock(bedFootPos.below(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(bedHeadPos.below(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(localPos(islandCenter, forward, right, -1, 0, 4), team.getWoolBlock().defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(localPos(islandCenter, forward, right, 1, 0, 4), team.getWoolBlock().defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(localPos(islandCenter, forward, right, -1, 0, 5), team.getWoolBlock().defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(localPos(islandCenter, forward, right, 1, 0, 5), team.getWoolBlock().defaultBlockState(), Block.UPDATE_CLIENTS);
        placeBed(level, bedFootPos, bedHeadPos, forward, team.getBedBlock());

        // Compute exact entity positions & yaw angles
        BlockPos spawnBlock = localPos(islandCenter, forward, right, 0, 1, -2);
        Vec3 spawnPos = new Vec3(spawnBlock.getX() + 0.5, spawnBlock.getY(), spawnBlock.getZ() + 0.5);
        float spawnYaw = directionToYaw(forward);

        Vec3 forgePos = new Vec3(forgeBlock.getX() + 0.5, forgeBlock.getY() + 1.15, forgeBlock.getZ() + 0.5);

        BlockPos itemShopBlock = localPos(islandCenter, forward, right, -4, 1, -1);
        Vec3 itemShopPos = new Vec3(itemShopBlock.getX() + 0.5, itemShopBlock.getY(), itemShopBlock.getZ() + 0.5);
        float itemShopYaw = directionToYaw(right); // Face inward toward center of island

        BlockPos upgradeShopBlock = localPos(islandCenter, forward, right, 4, 1, -1);
        Vec3 upgradeShopPos = new Vec3(upgradeShopBlock.getX() + 0.5, upgradeShopBlock.getY(), upgradeShopBlock.getZ() + 0.5);
        float upgradeShopYaw = directionToYaw(right.getOpposite()); // Face inward toward center of island

        return new BedWarsArena.TeamBase(
                team,
                islandCenter,
                spawnPos,
                spawnYaw,
                forgePos,
                bedFootPos,
                bedHeadPos,
                forward,
                itemShopPos,
                itemShopYaw,
                upgradeShopPos,
                upgradeShopYaw
        );
    }

    private static void buildShopAlcove(
            ServerLevel level,
            BlockPos islandCenter,
            Direction forward,
            Direction right,
            int sideR,
            int centerF,
            Block accentBlock
    ) {
        int outerR = sideR > 0 ? sideR + 1 : sideR - 1;
        for (int df = -1; df <= 1; df++) {
            for (int dy = 1; dy <= 3; dy++) {
                Block block = (dy == 3 && df == 0) ? accentBlock : Blocks.STONE_BRICKS;
                level.setBlock(
                        localPos(islandCenter, forward, right, outerR, dy, centerF + df),
                        block.defaultBlockState(),
                        Block.UPDATE_CLIENTS
                );
            }
            level.setBlock(
                    localPos(islandCenter, forward, right, sideR, 3, centerF + df),
                    Blocks.SMOOTH_STONE_SLAB.defaultBlockState(),
                    Block.UPDATE_CLIENTS
            );
        }
        level.setBlock(
                localPos(islandCenter, forward, right, sideR, 0, centerF),
                Blocks.CHISELED_STONE_BRICKS.defaultBlockState(),
                Block.UPDATE_CLIENTS
        );
    }

    private static void placeBed(
            ServerLevel level,
            BlockPos footPos,
            BlockPos headPos,
            Direction facing,
            Block bedBlock
    ) {
        BlockState footState = bedBlock.defaultBlockState()
                .setValue(BedBlock.FACING, facing)
                .setValue(BedBlock.PART, BedPart.FOOT)
                .setValue(BedBlock.OCCUPIED, false);
        BlockState headState = bedBlock.defaultBlockState()
                .setValue(BedBlock.FACING, facing)
                .setValue(BedBlock.PART, BedPart.HEAD)
                .setValue(BedBlock.OCCUPIED, false);
        level.setBlock(footPos, footState, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(headPos, headState, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static BlockPos localPos(BlockPos origin, Direction forward, Direction right, int r, int y, int f) {
        return origin.offset(
                forward.getStepX() * f + right.getStepX() * r,
                y,
                forward.getStepZ() * f + right.getStepZ() * r
        );
    }

    private static float directionToYaw(Direction dir) {
        return switch (dir) {
            case SOUTH -> 0.0f;
            case WEST -> 90.0f;
            case NORTH -> 180.0f;
            case EAST -> -90.0f;
            default -> 0.0f;
        };
    }
}
