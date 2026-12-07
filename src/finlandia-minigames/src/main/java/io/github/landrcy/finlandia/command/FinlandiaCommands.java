package io.github.landrcy.finlandia.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.landrcy.finlandia.FinlandiaMod;
import io.github.landrcy.finlandia.bedwars.BedWarsManager;
import io.github.landrcy.finlandia.bedwars.BedWarsSession;
import io.github.landrcy.finlandia.bedwars.BedWarsTeamColor;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import java.util.Locale;
import java.util.Optional;

/**
 * Brigadier command registration for {@code /bw} and {@code /finlandia}.
 */
public final class FinlandiaCommands {

    private FinlandiaCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, BedWarsManager bedWars) {
        SuggestionProvider<CommandSourceStack> arenaSuggestions = (ctx, builder) -> {
            String rem = builder.getRemaining().toLowerCase(Locale.ROOT);
            for (String name : bedWars.getArenaNames()) {
                if (name.startsWith(rem)) {
                    builder.suggest(name);
                }
            }
            return builder.buildFuture();
        };

        SuggestionProvider<CommandSourceStack> teamSuggestions = (ctx, builder) -> {
            String rem = builder.getRemaining().toLowerCase(Locale.ROOT);
            for (BedWarsTeamColor color : BedWarsTeamColor.values()) {
                String n = color.name().toLowerCase(Locale.ROOT);
                if (n.startsWith(rem)) {
                    builder.suggest(n);
                }
            }
            return builder.buildFuture();
        };

        LiteralArgumentBuilder<CommandSourceStack> bwRoot = buildBedWarsTree("bw", bedWars, arenaSuggestions, teamSuggestions);
        dispatcher.register(bwRoot);

        // /finlandia info + /finlandia bw ...
        dispatcher.register(Commands.literal("finlandia")
                .executes(ctx -> {
                    sendServerInfo(ctx.getSource(), bedWars);
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("version").executes(ctx -> {
                    sendServerInfo(ctx.getSource(), bedWars);
                    return Command.SINGLE_SUCCESS;
                }))
                .then(buildBedWarsTree("bw", bedWars, arenaSuggestions, teamSuggestions)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildBedWarsTree(
            String literal,
            BedWarsManager bedWars,
            SuggestionProvider<CommandSourceStack> arenaSuggestions,
            SuggestionProvider<CommandSourceStack> teamSuggestions
    ) {
        return Commands.literal(literal)
                .executes(ctx -> {
                    sendBedWarsHelp(ctx.getSource());
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("help").executes(ctx -> {
                    sendBedWarsHelp(ctx.getSource());
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("list").executes(ctx -> {
                    handleList(ctx.getSource(), bedWars);
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("create")
                        .requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_MODERATOR))
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String arenaName = StringArgumentType.getString(ctx, "arena");
                                    handleCreate(player, bedWars, arenaName);
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("join")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String arenaName = StringArgumentType.getString(ctx, "arena");
                                    bedWars.joinArena(player, arenaName);
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("team")
                        .then(Commands.argument("color", StringArgumentType.word())
                                .suggests(teamSuggestions)
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String raw = StringArgumentType.getString(ctx, "color");
                                    Optional<BedWarsTeamColor> colorOpt = BedWarsTeamColor.fromName(raw);
                                    if (colorOpt.isEmpty()) {
                                        player.sendSystemMessage(Component.literal("Valid teams: red, blue, green, yellow")
                                                .withStyle(ChatFormatting.RED));
                                        return 0;
                                    }
                                    bedWars.selectTeam(player, colorOpt.get());
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("leave").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    bedWars.leaveArena(player, false);
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("start")
                        .requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_MODERATOR))
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    String arenaName = StringArgumentType.getString(ctx, "arena");
                                    if (bedWars.forceStart(arenaName, ctx.getSource().getServer())) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("Force-started BedWars arena '" + arenaName + "'!")
                                                .withStyle(ChatFormatting.GREEN), true);
                                    } else {
                                        ctx.getSource().sendFailure(Component.literal("Could not start '" + arenaName
                                                + "' (ensure at least 1 player joined via /bw join " + arenaName + ")."));
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("stop")
                        .requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_MODERATOR))
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    String arenaName = StringArgumentType.getString(ctx, "arena");
                                    if (bedWars.forceStop(arenaName, ctx.getSource().getServer())) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("Stopped & reset BedWars arena '" + arenaName + "'.")
                                                .withStyle(ChatFormatting.YELLOW), true);
                                    } else {
                                        ctx.getSource().sendFailure(Component.literal("Unknown BedWars arena: " + arenaName));
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("delete")
                        .requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_MODERATOR))
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    String arenaName = StringArgumentType.getString(ctx, "arena");
                                    if (bedWars.deleteArena(arenaName, ctx.getSource().getServer())) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("Deleted BedWars arena '" + arenaName + "'.")
                                                .withStyle(ChatFormatting.YELLOW), true);
                                    } else {
                                        ctx.getSource().sendFailure(Component.literal("Unknown BedWars arena: " + arenaName));
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })));
    }

    private static void handleCreate(ServerPlayer player, BedWarsManager bedWars, String arenaName) {
        ServerLevel level = (ServerLevel) player.level();
        // Build floating stone BedWars arena safely in the sky above the player's current X/Z
        int buildY = Math.max(130, Math.min(220, player.getBlockY() + 30));
        BlockPos center = new BlockPos(player.getBlockX(), buildY, player.getBlockZ());
        try {
            bedWars.createAndBuildArena(level.getServer(), level, arenaName, center);
            player.sendSystemMessage(Component.literal("Built bare-bones stone BedWars arena '")
                    .withStyle(ChatFormatting.GREEN)
                    .append(Component.literal(arenaName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    .append(Component.literal("' at (" + center.getX() + ", " + center.getY() + ", " + center.getZ() + ")!")
                            .withStyle(ChatFormatting.GREEN)));
            player.sendSystemMessage(Component.literal("Join with ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("/bw join " + arenaName).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(" and force-start solo/early with ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("/bw start " + arenaName).withStyle(ChatFormatting.YELLOW)));
        } catch (IllegalStateException ex) {
            player.sendSystemMessage(Component.literal(ex.getMessage()).withStyle(ChatFormatting.RED));
        }
    }

    private static void handleList(CommandSourceStack source, BedWarsManager bedWars) {
        if (bedWars.getSessions().isEmpty()) {
            source.sendSuccess(() -> Component.literal("No BedWars arenas created yet. Use /bw create <name>!")
                    .withStyle(ChatFormatting.YELLOW), false);
            return;
        }
        source.sendSuccess(() -> Component.literal("• BedWars Arenas •").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        for (BedWarsSession session : bedWars.getSessions()) {
            source.sendSuccess(() -> Component.literal("  " + session.getArena().getName() + " ")
                    .withStyle(ChatFormatting.WHITE)
                    .append(Component.literal("[" + session.getState().name() + "] ").withStyle(ChatFormatting.AQUA))
                    .append(Component.literal("(" + session.getParticipantCount() + "/16 players)").withStyle(ChatFormatting.GRAY)), false);
        }
    }

    private static void sendServerInfo(CommandSourceStack source, BedWarsManager bedWars) {
        int online = source.getServer().getPlayerList().getPlayerCount();
        source.sendSuccess(() -> Component.literal("• " + FinlandiaMod.SERVER_NAME + " •")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        source.sendSuccess(() -> Component.literal("players online: " + online).withStyle(ChatFormatting.GREEN), false);
        source.sendSuccess(() -> Component.literal("version: " + FinlandiaMod.getModVersion()).withStyle(ChatFormatting.AQUA), false);
        source.sendSuccess(() -> Component.literal("Minigames: BedWars (/bw help) | Active arenas: " + bedWars.getSessions().size())
                .withStyle(ChatFormatting.GRAY), false);
    }

    private static void sendBedWarsHelp(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("• Finlandia BedWars Commands •").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        source.sendSuccess(() -> Component.literal("  /bw create <name>").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(" - Build a bare-bones stone BedWars arena").withStyle(ChatFormatting.GRAY)), false);
        source.sendSuccess(() -> Component.literal("  /bw join <name>").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(" - Join a BedWars arena").withStyle(ChatFormatting.GRAY)), false);
        source.sendSuccess(() -> Component.literal("  /bw team <red|blue|green|yellow>").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(" - Pick your team before start").withStyle(ChatFormatting.GRAY)), false);
        source.sendSuccess(() -> Component.literal("  /bw leave").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(" - Leave BedWars and restore your inventory").withStyle(ChatFormatting.GRAY)), false);
        source.sendSuccess(() -> Component.literal("  /bw start <name> | /bw stop <name> | /bw list").withStyle(ChatFormatting.GOLD), false);
    }
}
