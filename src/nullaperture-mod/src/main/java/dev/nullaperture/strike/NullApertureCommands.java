package dev.nullaperture.strike;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import dev.nullaperture.ModRegistries;
import dev.nullaperture.entity.NullApertureStrikeEntity;
import dev.nullaperture.entity.NullPylonEntity;
import dev.nullaperture.entity.TerrainSlabEntity;
import dev.nullaperture.item.P07DesignatorItem;
import dev.nullaperture.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class NullApertureCommands {
    private NullApertureCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("nullaperture")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("give").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    p.getInventory().add(new ItemStack(ModRegistries.P07_DESIGNATOR.get()));
                    ctx.getSource().sendSuccess(() -> Component.literal("[P-07] DESIGNATOR ISSUED").withStyle(ChatFormatting.AQUA), false);
                    return 1;
                }))
                .then(Commands.literal("fire").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    BlockHitResult hit = P07DesignatorItem.raycastTarget(p);
                    if (hit.getType() != HitResult.Type.BLOCK) {
                        ctx.getSource().sendFailure(Component.literal("[P-07] NO VECTOR IN RANGE (280m)"));
                        return 0;
                    }
                    Vec3 target = Vec3.atBottomCenterOf(hit.getBlockPos());
                    ServerLevel level = p.serverLevel();
                    level.addFreshEntity(new NullApertureStrikeEntity(level, target,
                            StrikeSettings.terrainDamage, StrikeSettings.knockback, StrikeSettings.cinemaMode));
                    ctx.getSource().sendSuccess(() -> Component.literal("[P-07] VECTOR LOCKED // PHASE COLLAPSE INITIATED").withStyle(ChatFormatting.AQUA), false);
                    return 1;
                }))
                .then(Commands.literal("stop").executes(ctx -> {
                    ServerLevel level = ctx.getSource().getLevel();
                    List<Entity> toRemove = new ArrayList<>();
                    for (Entity e : level.getAllEntities()) {
                        if (e instanceof NullApertureStrikeEntity s) {
                            s.forceStop(level);
                        } else if (e instanceof NullPylonEntity || e instanceof TerrainSlabEntity) {
                            toRemove.add(e);
                        }
                    }
                    for (Entity e : toRemove) e.discard();
                    ModNetwork.broadcastCue(level, ModNetwork.CUE_STOP_ALL, -1, 0, 0, 0);
                    ctx.getSource().sendSuccess(() -> Component.literal("[P-07] ALL ACTIVE STRIKES TERMINATED").withStyle(ChatFormatting.RED), false);
                    return 1;
                }))
                .then(Commands.literal("terrain")
                        .then(Commands.argument("enabled", BoolArgumentType.bool()).executes(ctx -> {
                            StrikeSettings.terrainDamage = BoolArgumentType.getBool(ctx, "enabled");
                            sync(ctx.getSource().getLevel());
                            ctx.getSource().sendSuccess(() -> Component.literal("[P-07] TERRAIN: " + (StrikeSettings.terrainDamage ? "ARMED" : "SIM")).withStyle(ChatFormatting.GRAY), false);
                            return 1;
                        })))
                .then(Commands.literal("knockback")
                        .then(Commands.argument("enabled", BoolArgumentType.bool()).executes(ctx -> {
                            StrikeSettings.knockback = BoolArgumentType.getBool(ctx, "enabled");
                            sync(ctx.getSource().getLevel());
                            ctx.getSource().sendSuccess(() -> Component.literal("[P-07] IMPACT: " + (StrikeSettings.knockback ? "LIVE" : "SAFE")).withStyle(ChatFormatting.GRAY), false);
                            return 1;
                        })))
                .then(Commands.literal("cinema")
                        .then(Commands.argument("enabled", BoolArgumentType.bool()).executes(ctx -> {
                            StrikeSettings.cinemaMode = BoolArgumentType.getBool(ctx, "enabled");
                            sync(ctx.getSource().getLevel());
                            ctx.getSource().sendSuccess(() -> Component.literal("[P-07] LETTERBOX HUD: " + (StrikeSettings.cinemaMode ? "ON" : "OFF")).withStyle(ChatFormatting.GRAY), false);
                            return 1;
                        })))
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "[P-07] TERRAIN=%s | IMPACT=%s | CINEMA=%s",
                            StrikeSettings.terrainDamage ? "ARMED" : "SIM",
                            StrikeSettings.knockback ? "LIVE" : "SAFE",
                            StrikeSettings.cinemaMode ? "ON" : "OFF"
                    )).withStyle(ChatFormatting.AQUA), false);
                    return 1;
                }))
        );
    }

    private static void sync(ServerLevel level) {
        ModNetwork.broadcastCue(level, ModNetwork.CUE_SETTINGS_SYNC, -1, 0, 0, 0);
    }
}
