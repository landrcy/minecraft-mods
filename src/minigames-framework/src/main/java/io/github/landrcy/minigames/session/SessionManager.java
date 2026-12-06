package io.github.landrcy.minigames.session;

import io.github.landrcy.minigames.api.GameDefinition;
import io.github.landrcy.minigames.api.GameTypeRegistry;
import io.github.landrcy.minigames.api.Minigame;
import io.github.landrcy.minigames.arena.Arena;
import io.github.landrcy.minigames.arena.ArenaManager;
import io.github.landrcy.minigames.player.PlayerStateService;
import io.github.landrcy.minigames.ui.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Coordinates all active {@link GameSession} instances, guarantees every player belongs to
 * at most one session, and drives the central server tick loop.
 */
public final class SessionManager {

    private final JavaPlugin plugin;
    private final ArenaManager arenaManager;
    private final GameTypeRegistry registry;
    private final PlayerStateService playerStates;
    private final MessageService messages;

    private final Map<String, GameSession> sessionsByArena = new LinkedHashMap<>();
    private final Map<UUID, GameSession> sessionsByPlayer = new LinkedHashMap<>();

    private int endingDelaySeconds = 5;
    private boolean enableBossBar = true;
    private boolean enableSidebar = true;

    private BukkitTask tickTask;
    private long tickCounter = 0L;

    public SessionManager(
            JavaPlugin plugin,
            ArenaManager arenaManager,
            GameTypeRegistry registry,
            PlayerStateService playerStates,
            MessageService messages
    ) {
        this.plugin = plugin;
        this.arenaManager = arenaManager;
        this.registry = registry;
        this.playerStates = playerStates;
        this.messages = messages;
    }

    public void configure(int endingDelaySeconds, boolean enableBossBar, boolean enableSidebar) {
        this.endingDelaySeconds = Math.max(1, endingDelaySeconds);
        this.enableBossBar = enableBossBar;
        this.enableSidebar = enableSidebar;
    }

    public void startTicker() {
        stopTicker();
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::onTick, 1L, 1L);
    }

    public void stopTicker() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
    }

    private void onTick() {
        tickCounter++;
        boolean isSecondBoundary = (tickCounter % 20L) == 0L;

        for (GameSession session : List.copyOf(sessionsByArena.values())) {
            session.tick();
            if (isSecondBoundary) {
                boolean finishedReset = session.tickSecond();
                if (finishedReset) {
                    cleanupEmptySession(session);
                }
            }
        }
    }

    public boolean joinArena(Player player, String arenaId) {
        if (isInSession(player.getUniqueId())) {
            messages.send(player, "<red>You are already in a minigame! Use <yellow>/mg leave <red>first.");
            return false;
        }

        Optional<Arena> arenaOpt = arenaManager.getArena(arenaId);
        if (arenaOpt.isEmpty()) {
            messages.send(player, "<red>Unknown arena: <white>" + arenaId);
            return false;
        }
        Arena arena = arenaOpt.get();

        if (!arena.isReady()) {
            String missing = String.join(", ", arena.getMissingSetupSteps());
            messages.send(player, "<red>Arena <white>" + arena.getId() + " <red>is not ready: <gray>" + missing);
            return false;
        }

        Optional<GameDefinition> defOpt = registry.getDefinition(arena.getGameType());
        if (defOpt.isEmpty()) {
            messages.send(player, "<red>Game type <white>" + arena.getGameType() + " <red>is not registered.");
            return false;
        }

        GameSession session = sessionsByArena.computeIfAbsent(arena.getId(), ignored -> {
            GameDefinition def = defOpt.get();
            Minigame instance = registry.createInstance(def.id(), arena);
            return new GameSession(
                    arena,
                    def,
                    instance,
                    playerStates,
                    messages,
                    plugin.getLogger(),
                    endingDelaySeconds,
                    enableBossBar,
                    enableSidebar
            );
        });

        if (session.addPlayer(player)) {
            sessionsByPlayer.put(player.getUniqueId(), session);
            return true;
        }
        cleanupEmptySession(session);
        return false;
    }

    public boolean leaveSession(Player player) {
        return leaveSession(player, false);
    }

    public boolean leaveSession(Player player, boolean silent) {
        GameSession session = sessionsByPlayer.remove(player.getUniqueId());
        if (session == null) {
            if (!silent) {
                messages.send(player, "<red>You are not currently in a minigame.");
            }
            return false;
        }
        session.removePlayer(player, silent);
        cleanupEmptySession(session);
        return true;
    }

    public boolean forceStartArena(String arenaId) {
        Optional<GameSession> sessionOpt = getSessionByArena(arenaId);
        return sessionOpt.map(GameSession::forceStart).orElse(false);
    }

    public boolean forceStopArena(String arenaId, String reason) {
        Optional<GameSession> sessionOpt = getSessionByArena(arenaId);
        if (sessionOpt.isEmpty()) {
            return false;
        }
        GameSession session = sessionOpt.get();
        session.forceStop(reason);
        return true;
    }

    public void shutdownAll() {
        stopTicker();
        for (GameSession session : List.copyOf(sessionsByArena.values())) {
            for (UUID uuid : List.copyOf(session.getParticipants())) {
                sessionsByPlayer.remove(uuid);
            }
            session.resetImmediately();
        }
        sessionsByArena.clear();
        sessionsByPlayer.clear();
    }

    public Optional<GameSession> getSessionByPlayer(UUID playerId) {
        return Optional.ofNullable(sessionsByPlayer.get(playerId));
    }

    public Optional<GameSession> getSessionByArena(String arenaId) {
        if (arenaId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(sessionsByArena.get(arenaId.trim().toLowerCase(Locale.ROOT)));
    }

    public boolean isInSession(UUID playerId) {
        return sessionsByPlayer.containsKey(playerId);
    }

    public Collection<GameSession> getActiveSessions() {
        return Collections.unmodifiableCollection(sessionsByArena.values());
    }

    private void cleanupEmptySession(GameSession session) {
        // Ensure player index never holds stale entries after a session reset
        sessionsByPlayer.entrySet().removeIf(entry -> entry.getValue() == session
                && !session.containsPlayer(entry.getKey()));
        if (session.getParticipantCount() == 0 && !session.getState().isRunning()) {
            sessionsByArena.remove(session.getArena().getId(), session);
        }
    }
}
