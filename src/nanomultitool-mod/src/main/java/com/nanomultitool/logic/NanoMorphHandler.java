package com.nanomultitool.logic;

import com.nanomultitool.NanoMultiToolMod;
import com.nanomultitool.item.NanoMultiToolItem;
import com.nanomultitool.item.ToolForm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

/**
 * Handles mid-swing auto-morphing (Pickaxe / Clean Shovel / Axe / Sword)
 * and Tier-2 MEGA abilities (3x3 Pickaxe/Shovel mining, Axe tree vein-chop, Sword crimson cleave).
 */
@EventBusSubscriber(modid = NanoMultiToolMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class NanoMorphHandler {
    private static final ThreadLocal<Boolean> RECURSING = ThreadLocal.withInitial(() -> false);

    private NanoMorphHandler() {
    }

    /** Instant mid-swing auto-morph when clicking/swinging at any block! */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof NanoMultiToolItem)) return;

        Level level = event.getLevel();
        BlockState state = level.getBlockState(event.getPos());
        ToolForm optimal = NanoMultiToolItem.determineBestFormForBlock(state);
        NanoMultiToolItem.morphWithFeedback(level, player, stack, optimal);
    }

    /** Instant mid-swing auto-morph into Sword + MEGA Sword crimson AoE cleave on entity attack! */
    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof NanoMultiToolItem)) return;

        Level level = player.level();
        NanoMultiToolItem.morphWithFeedback(level, player, stack, ToolForm.SWORD);

        if (!level.isClientSide && NanoMultiToolItem.isMega(stack, ToolForm.SWORD)
                && event.getTarget() instanceof LivingEntity mainTarget) {
            // MEGA Sword bonus crimson damage + AoE crimson plasma slash
            mainTarget.hurt(level.damageSources().playerAttack(player), 6.5F);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK,
                        mainTarget.getX(), mainTarget.getY() + 1.0, mainTarget.getZ(), 2, 0.4, 0.2, 0.4, 0);
                sl.sendParticles(NanoMultiToolItem.CRIMSON_SPARK,
                        mainTarget.getX(), mainTarget.getY() + 1.0, mainTarget.getZ(), 18, 1.1, 0.4, 1.1, 0.08);
                sl.playSound(null, mainTarget.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                        SoundSource.PLAYERS, 1.0F, 0.72F);

                List<LivingEntity> nearby = sl.getEntitiesOfClass(LivingEntity.class,
                        new AABB(mainTarget.blockPosition()).inflate(3.0),
                        e -> e != player && e != mainTarget && e.isAlive());
                for (LivingEntity mob : nearby) {
                    mob.hurt(level.damageSources().playerAttack(player), 7.5F);
                    mob.push((mob.getX() - player.getX()) * 0.35, 0.25, (mob.getZ() - player.getZ()) * 0.35);
                    mob.hurtMarked = true;
                }
            }
        }
    }

    /** MEGA Pickaxe 3x3 mining, MEGA Shovel 3x3 excavation, and MEGA Axe tree vein-chopper! */
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (RECURSING.get()) return;
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isShiftKeyDown()) return;

        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof NanoMultiToolItem)) return;

        ServerLevel level = player.serverLevel();
        BlockPos origin = event.getPos();
        BlockState brokenState = event.getState();
        ToolForm best = NanoMultiToolItem.determineBestFormForBlock(brokenState);
        NanoMultiToolItem.morphWithFeedback(level, player, stack, best);

        if (!NanoMultiToolItem.isMega(stack, best)) {
            return;
        }

        RECURSING.set(true);
        try {
            if (best == ToolForm.AXE && brokenState.is(BlockTags.LOGS)) {
                chopConnectedTree(level, player, origin, 32);
            } else if ((best == ToolForm.PICKAXE && brokenState.is(BlockTags.MINEABLE_WITH_PICKAXE))
                    || (best == ToolForm.SHOVEL && brokenState.is(BlockTags.MINEABLE_WITH_SHOVEL))) {
                mine3x3(level, player, origin, best);
            }
        } finally {
            RECURSING.set(false);
        }
    }

    private static void mine3x3(ServerLevel level, ServerPlayer player, BlockPos center, ToolForm form) {
        Direction look = Direction.orderedByNearest(player)[0];
        Direction.Axis axis = look.getAxis();
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) continue;
                BlockPos p = switch (axis) {
                    case Y -> center.offset(a, 0, b);
                    case X -> center.offset(0, a, b);
                    case Z -> center.offset(a, b, 0);
                };
                BlockState st = level.getBlockState(p);
                if (st.isAir() || st.getDestroySpeed(level, p) < 0) continue;
                boolean matches = form == ToolForm.PICKAXE
                        ? st.is(BlockTags.MINEABLE_WITH_PICKAXE)
                        : st.is(BlockTags.MINEABLE_WITH_SHOVEL);
                if (matches) {
                    player.gameMode.destroyBlock(p);
                }
            }
        }
    }

    private static void chopConnectedTree(ServerLevel level, ServerPlayer player, BlockPos start, int maxLogs) {
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        queue.add(start);
        visited.add(start);
        int broken = 0;

        while (!queue.isEmpty() && broken < maxLogs) {
            BlockPos cur = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos next = cur.offset(dx, dy, dz);
                        if (!visited.add(next)) continue;
                        BlockState st = level.getBlockState(next);
                        if (st.is(BlockTags.LOGS)) {
                            player.gameMode.destroyBlock(next);
                            broken++;
                            queue.add(next);
                            if (broken >= maxLogs) return;
                        }
                    }
                }
            }
        }
    }
}
