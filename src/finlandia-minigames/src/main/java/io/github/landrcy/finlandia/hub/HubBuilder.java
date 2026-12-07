package io.github.landrcy.finlandia.hub;

import io.github.landrcy.finlandia.FinlandiaMod;
import io.github.landrcy.finlandia.core.FinlandiaWorlds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Builds the sleek floating stone-and-quartz Finlandia Hub Lobby inside the pure void dimension.
 */
public final class HubBuilder {

    private static boolean hubBuilt = false;

    private HubBuilder() {}

    public static void ensureHubBuilt(ServerLevel voidLevel) {
        BlockPos c = FinlandiaWorlds.HUB_CENTER;
        if (hubBuilt && !voidLevel.getBlockState(c).isAir()) {
            return;
        }
        hubBuilt = true;

        int cx = c.getX();
        int cy = c.getY();
        int cz = c.getZ();

        // Circular stone-brick & quartz floating hub plaza (radius 14) with tapered stone underside
        for (int dy = -4; dy <= 0; dy++) {
            int r = 14 + dy * 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    if (dist > r + 0.3) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(cx + dx, cy + dy, cz + dz);
                    Block block;
                    if (dy == 0) {
                        if (dist > r - 1.2) {
                            block = Blocks.POLISHED_DEEPSLATE;
                        } else if (dist < 3.5) {
                            block = Blocks.CHISELED_STONE_BRICKS;
                        } else if ((Math.abs(dx) <= 1 || Math.abs(dz) <= 1) && dist < r - 1.5) {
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
                    voidLevel.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }

        // Four corner stone beacon monuments lighting up the sky hub
        int[][] corners = {{9, 9}, {9, -9}, {-9, 9}, {-9, -9}};
        for (int[] off : corners) {
            BlockPos p = new BlockPos(cx + off[0], cy + 1, cz + off[1]);
            voidLevel.setBlock(p, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
            voidLevel.setBlock(p.above(1), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            voidLevel.setBlock(p.above(2), Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
            voidLevel.setBlock(p.above(3), Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        // Remove any previous hub hologram and place fresh welcome hologram
        AABB box = new AABB(cx - 16, cy - 2, cz - 16, cx + 16, cy + 12, cz + 16);
        for (Entity e : voidLevel.getEntities((Entity) null, box, ent -> ent.entityTags().contains("finlandia_hub_holo"))) {
            e.discard();
        }
        Display.TextDisplay holo = EntityTypes.TEXT_DISPLAY.create(voidLevel, EntitySpawnReason.COMMAND);
        if (holo != null) {
            holo.setPos(cx + 0.5, cy + 3.6, cz - 5.5);
            holo.setBillboardConstraints(Display.BillboardConstraints.CENTER);
            holo.setNoGravity(true);
            holo.setPermanentlyInvulnerable(true);
            holo.addTag("finlandia_hub_holo");
            holo.setText(Component.literal("• " + FinlandiaMod.SERVER_NAME + " •")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal("\n"))
                    .append(Component.literal("Right-click your ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("★ Nether Star").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                    .append(Component.literal(" to play!").withStyle(ChatFormatting.GRAY)));
            voidLevel.addFreshEntity(holo);
        }
    }

    public static Vec3 getSpawnPos() {
        BlockPos c = FinlandiaWorlds.HUB_CENTER;
        return new Vec3(c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 4.5);
    }

    public static void markNeedsRebuild() {
        hubBuilt = false;
    }
}
