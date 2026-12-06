package io.github.landrcy.minigames.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.github.landrcy.minigames.MinigamesPlugin;
import io.github.landrcy.minigames.api.GameDefinition;
import io.github.landrcy.minigames.api.GameTypeRegistry;
import io.github.landrcy.minigames.arena.Arena;
import io.github.landrcy.minigames.arena.ArenaBounds;
import io.github.landrcy.minigames.arena.ArenaManager;
import io.github.landrcy.minigames.arena.SpawnPoint;
import io.github.landrcy.minigames.session.GameSession;
import io.github.landrcy.minigames.session.SessionManager;
import io.github.landrcy.minigames.ui.LobbyGui;
import io.github.landrcy.minigames.ui.MessageService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Paper 26.3 Brigadier command tree for {@code /minigame} (alias {@code /mg}).
 */
public final class MinigameCommands {

    private static final String PERM_PLAY = "minigames.play";
    private static final String PERM_ADMIN = "minigames.admin";

    private final MinigamesPlugin plugin;
    private final ArenaManager arenaManager;
    private final GameTypeRegistry registry;
    private final SessionManager sessionManager;
    private final LobbyGui lobbyGui;
    private final MessageService messages;

    public MinigameCommands(
            MinigamesPlugin plugin,
            ArenaManager arenaManager,
            GameTypeRegistry registry,
            SessionManager sessionManager,
            LobbyGui lobbyGui,
            MessageService messages
    ) {
        this.plugin = plugin;
        this.arenaManager = arenaManager;
        this.registry = registry;
        this.sessionManager = sessionManager;
        this.lobbyGui = lobbyGui;
        this.messages = messages;
    }

    public LiteralCommandNode<CommandSourceStack> buildRoot() {
        SuggestionProvider<CommandSourceStack> arenaSuggestions = (ctx, builder) -> {
            String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
            for (String id : arenaManager.getArenaIds()) {
                if (id.startsWith(remaining)) {
                    builder.suggest(id);
                }
            }
            return builder.buildFuture();
        };

        SuggestionProvider<CommandSourceStack> gameTypeSuggestions = (ctx, builder) -> {
            String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
            for (String id : registry.getRegisteredIds()) {
                if (id.startsWith(remaining)) {
                    builder.suggest(id);
                }
            }
            return builder.buildFuture();
        };

        return Commands.literal("minigame")
                .requires(src -> src.getSender().hasPermission(PERM_PLAY))
                .executes(ctx -> {
                    sendHelp(ctx.getSource().getSender());
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("help").executes(ctx -> {
                    sendHelp(ctx.getSource().getSender());
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("list").executes(ctx -> {
                    handleList(ctx.getSource().getSender());
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("menu").executes(ctx -> {
                    Player player = requirePlayer(ctx.getSource().getSender());
                    if (player != null) {
                        lobbyGui.open(player);
                    }
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("join")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    Player player = requirePlayer(ctx.getSource().getSender());
                                    if (player != null) {
                                        String arenaId = StringArgumentType.getString(ctx, "arena");
                                        sessionManager.joinArena(player, arenaId);
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("leave").executes(ctx -> {
                    Player player = requirePlayer(ctx.getSource().getSender());
                    if (player != null) {
                        sessionManager.leaveSession(player);
                    }
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("status").executes(ctx -> {
                    Player player = requirePlayer(ctx.getSource().getSender());
                    if (player != null) {
                        handleStatus(player);
                    }
                    return Command.SINGLE_SUCCESS;
                }))
                .then(buildAdminSubtree(arenaSuggestions, gameTypeSuggestions))
                .build();
    }

    private com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> buildAdminSubtree(
            SuggestionProvider<CommandSourceStack> arenaSuggestions,
            SuggestionProvider<CommandSourceStack> gameTypeSuggestions
    ) {
        return Commands.literal("admin")
                .requires(src -> src.getSender().hasPermission(PERM_ADMIN))
                .then(Commands.literal("create")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .then(Commands.argument("gameType", StringArgumentType.word())
                                        .suggests(gameTypeSuggestions)
                                        .executes(ctx -> {
                                            Player player = requirePlayer(ctx.getSource().getSender());
                                            if (player != null) {
                                                handleCreateArena(
                                                        player,
                                                        StringArgumentType.getString(ctx, "arena"),
                                                        StringArgumentType.getString(ctx, "gameType")
                                                );
                                            }
                                            return Command.SINGLE_SUCCESS;
                                        }))))
                .then(Commands.literal("delete")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    handleDeleteArena(
                                            ctx.getSource().getSender(),
                                            StringArgumentType.getString(ctx, "arena")
                                    );
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("setlobby")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    Player player = requirePlayer(ctx.getSource().getSender());
                                    if (player != null) {
                                        handleSetLobby(player, StringArgumentType.getString(ctx, "arena"));
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("setspectator")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    Player player = requirePlayer(ctx.getSource().getSender());
                                    if (player != null) {
                                        handleSetSpectator(player, StringArgumentType.getString(ctx, "arena"));
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("addspawn")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    Player player = requirePlayer(ctx.getSource().getSender());
                                    if (player != null) {
                                        handleAddSpawn(player, StringArgumentType.getString(ctx, "arena"));
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("clearspawns")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    handleClearSpawns(
                                            ctx.getSource().getSender(),
                                            StringArgumentType.getString(ctx, "arena")
                                    );
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("setpos1")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    Player player = requirePlayer(ctx.getSource().getSender());
                                    if (player != null) {
                                        handleSetCorner(player, StringArgumentType.getString(ctx, "arena"), 1);
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("setpos2")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    Player player = requirePlayer(ctx.getSource().getSender());
                                    if (player != null) {
                                        handleSetCorner(player, StringArgumentType.getString(ctx, "arena"), 2);
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("setplayers")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .then(Commands.argument("min", IntegerArgumentType.integer(1, 100))
                                        .then(Commands.argument("max", IntegerArgumentType.integer(1, 100))
                                                .executes(ctx -> {
                                                    handleSetPlayers(
                                                            ctx.getSource().getSender(),
                                                            StringArgumentType.getString(ctx, "arena"),
                                                            IntegerArgumentType.getInteger(ctx, "min"),
                                                            IntegerArgumentType.getInteger(ctx, "max")
                                                    );
                                                    return Command.SINGLE_SUCCESS;
                                                })))))
                .then(Commands.literal("info")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    handleArenaInfo(
                                            ctx.getSource().getSender(),
                                            StringArgumentType.getString(ctx, "arena")
                                    );
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("start")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    String arenaId = StringArgumentType.getString(ctx, "arena");
                                    if (sessionManager.forceStartArena(arenaId)) {
                                        messages.send(ctx.getSource().getSender(),
                                                "<green>Force-started arena <white>" + arenaId + "<green>.");
                                    } else {
                                        messages.send(ctx.getSource().getSender(),
                                                "<red>Cannot force-start <white>" + arenaId
                                                        + " <red>(no waiting players or already active).");
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("stop")
                        .then(Commands.argument("arena", StringArgumentType.word())
                                .suggests(arenaSuggestions)
                                .executes(ctx -> {
                                    String arenaId = StringArgumentType.getString(ctx, "arena");
                                    if (sessionManager.forceStopArena(arenaId, "Stopped by admin.")) {
                                        messages.send(ctx.getSource().getSender(),
                                                "<yellow>Stopped active session in <white>" + arenaId + "<yellow>.");
                                    } else {
                                        messages.send(ctx.getSource().getSender(),
                                                "<red>No active session found for arena <white>" + arenaId + "<red>.");
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("reload").executes(ctx -> {
                    plugin.reloadFramework();
                    messages.send(ctx.getSource().getSender(), "<green>Reloaded config.yml and arenas.yml.");
                    return Command.SINGLE_SUCCESS;
                }));
    }

    private void handleList(CommandSender sender) {
        messages.send(sender, "<gold><bold>Registered Minigame Types</bold> <dark_gray>(" + registry.size() + "):");
        for (GameDefinition def : registry.getDefinitions()) {
            messages.sendRaw(sender, "  <yellow>" + def.id() + " <dark_gray>- <white>" + def.displayName()
                    + " <gray>(" + def.defaultMinPlayers() + "-" + def.defaultMaxPlayers() + " players)");
        }

        messages.send(sender, "<gold><bold>Configured Arenas</bold> <dark_gray>(" + arenaManager.getAllArenas().size() + "):");
        if (arenaManager.getAllArenas().isEmpty()) {
            messages.sendRaw(sender, "  <gray>None yet. Use <yellow>/mg admin create <name> <gameType>");
            return;
        }
        for (Arena arena : arenaManager.getAllArenas()) {
            Optional<GameSession> sessionOpt = sessionManager.getSessionByArena(arena.getId());
            String status = !arena.isReady()
                    ? "<red>INCOMPLETE"
                    : sessionOpt.map(s -> "<aqua>" + s.getState().name()
                            + " (" + s.getParticipantCount() + "/" + arena.getMaxPlayers() + ")")
                    .orElse("<green>READY (0/" + arena.getMaxPlayers() + ")");
            messages.sendRaw(sender, "  <white>" + arena.getId()
                    + " <dark_gray>[<yellow>" + arena.getGameType() + "<dark_gray>] " + status);
        }
    }

    private void handleStatus(Player player) {
        Optional<GameSession> sessionOpt = sessionManager.getSessionByPlayer(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            messages.send(player, "<gray>You are not in a minigame. Use <yellow>/mg list <gray>or <yellow>/mg menu<gray>.");
            return;
        }
        GameSession s = sessionOpt.get();
        messages.send(player, "<gold>" + s.getDefinition().displayName()
                + " <dark_gray>| <gray>Arena: <white>" + s.getArena().getId()
                + " <dark_gray>| <gray>State: <yellow>" + s.getState().name()
                + " <dark_gray>| <gray>Players: <aqua>" + s.getParticipantCount() + "/" + s.getArena().getMaxPlayers()
                + " <dark_gray>| <gray>Score: <green>" + s.getScore(player.getUniqueId()));
    }

    private void handleCreateArena(Player player, String arenaId, String gameType) {
        Optional<GameDefinition> defOpt = registry.getDefinition(gameType);
        if (defOpt.isEmpty()) {
            messages.send(player, "<red>Unknown game type <white>" + gameType
                    + "<red>. Registered types: <yellow>" + String.join(", ", registry.getRegisteredIds()));
            return;
        }
        GameDefinition def = defOpt.get();
        try {
            Arena arena = arenaManager.createArena(
                    arenaId,
                    def.id(),
                    player.getWorld().getName(),
                    def.defaultMinPlayers(),
                    def.defaultMaxPlayers()
            );
            messages.send(player, "<green>Created arena <white>" + arena.getId()
                    + " <green>for game type <yellow>" + def.id() + "<green>.");
            messages.send(player, "<gray>Next: stand at lobby & run <yellow>/mg admin setlobby " + arena.getId()
                    + "<gray>, then add spawns with <yellow>/mg admin addspawn " + arena.getId() + "<gray>.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            messages.send(player, "<red>" + ex.getMessage());
        }
    }

    private void handleDeleteArena(CommandSender sender, String arenaId) {
        sessionManager.forceStopArena(arenaId, "Arena deleted.");
        if (arenaManager.deleteArena(arenaId)) {
            messages.send(sender, "<green>Deleted arena <white>" + arenaId + "<green>.");
        } else {
            messages.send(sender, "<red>Unknown arena: <white>" + arenaId);
        }
    }

    private void handleSetLobby(Player player, String arenaId) {
        Arena arena = requireArena(player, arenaId);
        if (arena == null) {
            return;
        }
        SpawnPoint sp = SpawnPoint.fromLocation(player.getLocation());
        arena.setLobbySpawn(sp);
        arenaManager.save();
        messages.send(player, "<green>Set lobby spawn for <white>" + arena.getId() + " <gray>-> " + sp.formatShort());
    }

    private void handleSetSpectator(Player player, String arenaId) {
        Arena arena = requireArena(player, arenaId);
        if (arena == null) {
            return;
        }
        SpawnPoint sp = SpawnPoint.fromLocation(player.getLocation());
        arena.setSpectatorSpawn(sp);
        arenaManager.save();
        messages.send(player, "<green>Set spectator spawn for <white>" + arena.getId() + " <gray>-> " + sp.formatShort());
    }

    private void handleAddSpawn(Player player, String arenaId) {
        Arena arena = requireArena(player, arenaId);
        if (arena == null) {
            return;
        }
        SpawnPoint sp = SpawnPoint.fromLocation(player.getLocation());
        arena.addGameSpawn(sp);
        arenaManager.save();
        messages.send(player, "<green>Added spawn #" + arena.getGameSpawns().size()
                + " for <white>" + arena.getId() + " <gray>-> " + sp.formatShort());
    }

    private void handleClearSpawns(CommandSender sender, String arenaId) {
        Arena arena = requireArena(sender, arenaId);
        if (arena == null) {
            return;
        }
        arena.clearGameSpawns();
        arenaManager.save();
        messages.send(sender, "<yellow>Cleared all game spawns for <white>" + arena.getId() + "<yellow>.");
    }

    private void handleSetCorner(Player player, String arenaId, int cornerIndex) {
        Arena arena = requireArena(player, arenaId);
        if (arena == null) {
            return;
        }
        SpawnPoint sp = SpawnPoint.fromLocation(player.getLocation());
        if (cornerIndex == 1) {
            arena.setCorner1(sp);
        } else {
            arena.setCorner2(sp);
        }
        arenaManager.save();
        messages.send(player, "<green>Set corner " + cornerIndex + " for <white>" + arena.getId()
                + " <gray>at " + sp.formatShort());
        arena.getBounds().ifPresent(bounds ->
                messages.send(player, "<gray>Arena bounds active: <aqua>" + bounds.formatShort()
                        + " <dark_gray>(" + bounds.volume() + " blocks)"));
    }

    private void handleSetPlayers(CommandSender sender, String arenaId, int min, int max) {
        Arena arena = requireArena(sender, arenaId);
        if (arena == null) {
            return;
        }
        if (max < min) {
            messages.send(sender, "<red>Max players (" + max + ") cannot be less than min players (" + min + ").");
            return;
        }
        arena.setMinPlayers(min);
        arena.setMaxPlayers(max);
        arenaManager.save();
        messages.send(sender, "<green>Updated player limits for <white>" + arena.getId()
                + " <gray>to <aqua>" + min + " - " + max + "<gray>.");
    }

    private void handleArenaInfo(CommandSender sender, String arenaId) {
        Arena arena = requireArena(sender, arenaId);
        if (arena == null) {
            return;
        }
        messages.send(sender, "<gold><bold>Arena Info: " + arena.getId());
        messages.sendRaw(sender, "  <gray>Game Type: <yellow>" + arena.getGameType());
        messages.sendRaw(sender, "  <gray>World: <white>" + arena.getWorldName());
        messages.sendRaw(sender, "  <gray>Players: <aqua>" + arena.getMinPlayers() + " - " + arena.getMaxPlayers());
        messages.sendRaw(sender, "  <gray>Lobby Spawn: <white>"
                + arena.getLobbySpawn().map(SpawnPoint::formatShort).orElse("<red>Not set"));
        messages.sendRaw(sender, "  <gray>Spectator Spawn: <white>"
                + arena.getSpectatorSpawn().map(SpawnPoint::formatShort).orElse("<gray>Defaults to lobby"));
        messages.sendRaw(sender, "  <gray>Game Spawns: <aqua>" + arena.getGameSpawns().size());
        messages.sendRaw(sender, "  <gray>Bounds: <white>"
                + arena.getBounds().map(ArenaBounds::formatShort).orElse("<gray>Unbounded"));
        List<String> missing = arena.getMissingSetupSteps();
        if (missing.isEmpty()) {
            messages.sendRaw(sender, "  <gray>Status: <green><bold>READY");
        } else {
            messages.sendRaw(sender, "  <gray>Status: <red>Missing: " + String.join(", ", missing));
        }
    }

    private void sendHelp(CommandSender sender) {
        messages.send(sender, "<gold><bold>Minigames Commands:");
        messages.sendRaw(sender, "  <yellow>/mg menu <dark_gray>- <gray>Open the minigame selector GUI");
        messages.sendRaw(sender, "  <yellow>/mg list <dark_gray>- <gray>List registered game types & arenas");
        messages.sendRaw(sender, "  <yellow>/mg join <arena> <dark_gray>- <gray>Join an arena");
        messages.sendRaw(sender, "  <yellow>/mg leave <dark_gray>- <gray>Leave your current game");
        messages.sendRaw(sender, "  <yellow>/mg status <dark_gray>- <gray>Check your current match status");
        if (sender.hasPermission(PERM_ADMIN)) {
            messages.sendRaw(sender, "  <gold>/mg admin create <arena> <gameType>");
            messages.sendRaw(sender, "  <gold>/mg admin setlobby|setspectator|addspawn|clearspawns <arena>");
            messages.sendRaw(sender, "  <gold>/mg admin setpos1|setpos2 <arena>");
            messages.sendRaw(sender, "  <gold>/mg admin setplayers <arena> <min> <max>");
            messages.sendRaw(sender, "  <gold>/mg admin info|start|stop|delete <arena> | reload");
        }
    }

    private Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        messages.send(sender, "<red>Only players can run this command.");
        return null;
    }

    private Arena requireArena(CommandSender sender, String arenaId) {
        Optional<Arena> arenaOpt = arenaManager.getArena(arenaId);
        if (arenaOpt.isEmpty()) {
            messages.send(sender, "<red>Unknown arena: <white>" + arenaId);
            return null;
        }
        return arenaOpt.get();
    }
}
