package io.github.landrcy.minigames;

import io.github.landrcy.minigames.api.GameTypeRegistry;
import io.github.landrcy.minigames.arena.ArenaManager;
import io.github.landrcy.minigames.arena.SpawnPoint;
import io.github.landrcy.minigames.command.MinigameCommands;
import io.github.landrcy.minigames.games.TemplateMinigame;
import io.github.landrcy.minigames.listener.SessionEventBridge;
import io.github.landrcy.minigames.player.PlayerStateService;
import io.github.landrcy.minigames.session.SessionManager;
import io.github.landrcy.minigames.ui.LobbyGui;
import io.github.landrcy.minigames.ui.MessageService;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * Main entrypoint for the server-side Minigames framework on Paper 26.3.
 */
public final class MinigamesPlugin extends JavaPlugin {

    private MessageService messageService;
    private PlayerStateService playerStateService;
    private GameTypeRegistry gameTypeRegistry;
    private ArenaManager arenaManager;
    private SessionManager sessionManager;
    private LobbyGui lobbyGui;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.messageService = new MessageService(getConfig().getString("messages.prefix"));
        this.playerStateService = new PlayerStateService();
        this.gameTypeRegistry = new GameTypeRegistry();
        this.arenaManager = new ArenaManager(this);
        this.sessionManager = new SessionManager(this, arenaManager, gameTypeRegistry, playerStateService, messageService);
        this.lobbyGui = new LobbyGui(arenaManager, gameTypeRegistry, sessionManager, messageService);

        applyConfigSettings();
        registerBuiltInGames();
        arenaManager.load();

        // Register centralized listeners
        getServer().getPluginManager().registerEvents(new SessionEventBridge(sessionManager, getLogger()), this);
        getServer().getPluginManager().registerEvents(lobbyGui, this);

        // Register modern Paper Brigadier commands (/minigame and /mg)
        MinigameCommands commandHandler = new MinigameCommands(
                this, arenaManager, gameTypeRegistry, sessionManager, lobbyGui, messageService
        );
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(
                        commandHandler.buildRoot(),
                        "Join, manage, and configure server-side minigames",
                        List.of("mg")
                )
        );

        sessionManager.startTicker();
        getLogger().info("Minigames framework enabled (" + gameTypeRegistry.size() + " game type(s), "
                + arenaManager.getAllArenas().size() + " arena(s)).");
    }

    @Override
    public void onDisable() {
        if (sessionManager != null) {
            sessionManager.shutdownAll();
        }
        if (arenaManager != null) {
            arenaManager.save();
        }
        getLogger().info("Minigames framework disabled cleanly.");
    }

    /**
     * Reloads {@code config.yml} and {@code arenas.yml} without dropping registered game types.
     */
    public void reloadFramework() {
        reloadConfig();
        applyConfigSettings();
        arenaManager.load();
    }

    private void applyConfigSettings() {
        messageService.setPrefix(getConfig().getString("messages.prefix"));
        sessionManager.configure(
                getConfig().getInt("session.ending-delay-seconds", 5),
                getConfig().getBoolean("session.enable-bossbar", true),
                getConfig().getBoolean("session.enable-sidebar", true)
        );
        if (getConfig().getBoolean("fallback-lobby.enabled", false)) {
            playerStateService.setFallbackLobby(new SpawnPoint(
                    getConfig().getString("fallback-lobby.world", "world"),
                    getConfig().getDouble("fallback-lobby.x", 0.5),
                    getConfig().getDouble("fallback-lobby.y", 64.0),
                    getConfig().getDouble("fallback-lobby.z", 0.5),
                    (float) getConfig().getDouble("fallback-lobby.yaw", 0.0),
                    (float) getConfig().getDouble("fallback-lobby.pitch", 0.0)
            ));
        } else {
            playerStateService.setFallbackLobby(null);
        }
    }

    /**
     * Register minigame implementations here as you build them.
     */
    private void registerBuiltInGames() {
        if (getConfig().getBoolean("session.register-template-game", true)) {
            gameTypeRegistry.register(TemplateMinigame.DEFINITION, TemplateMinigame::new);
        }
    }

    // --- Public service accessors for extension modules / addon plugins ---

    public GameTypeRegistry getGameTypeRegistry() {
        return gameTypeRegistry;
    }

    public ArenaManager getArenaManager() {
        return arenaManager;
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }

    public PlayerStateService getPlayerStateService() {
        return playerStateService;
    }

    public MessageService getMessageService() {
        return messageService;
    }
}
