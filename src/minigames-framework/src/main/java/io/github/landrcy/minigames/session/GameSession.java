package io.github.landrcy.minigames.session;

import io.github.landrcy.minigames.api.GameDefinition;
import io.github.landrcy.minigames.api.GameResult;
import io.github.landrcy.minigames.api.GameRules;
import io.github.landrcy.minigames.api.GameState;
import io.github.landrcy.minigames.api.Minigame;
import io.github.landrcy.minigames.arena.Arena;
import io.github.landrcy.minigames.arena.SpawnPoint;
import io.github.landrcy.minigames.player.PlayerStateService;
import io.github.landrcy.minigames.ui.MessageService;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Runtime state machine for a single minigame match hosted in an {@link Arena}.
 * <p>
 * Drives lifecycle transitions ({@code WAITING -> STARTING -> ACTIVE -> ENDING -> RESETTING -> WAITING}),
 * participant/spectator membership, scoreboards, boss bars, scores, and arena block rollback.
 */
public final class GameSession {

    private final UUID sessionId = UUID.randomUUID();
    private final Arena arena;
    private final GameDefinition definition;
    private final Minigame minigame;
    private final PlayerStateService playerStates;
    private final MessageService messages;
    private final Logger logger;
    private final int endingDelaySeconds;
    private final boolean enableBossBar;
    private final boolean enableSidebar;

    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Set<UUID> alivePlayers = new LinkedHashSet<>();
    private final Set<UUID> spectators = new LinkedHashSet<>();
    private final Map<UUID, Integer> scores = new LinkedHashMap<>();

    private final BlockRollbackTracker rollbackTracker = new BlockRollbackTracker();
    private final SessionSidebar sidebar;
    private final BossBar bossBar;

    private GameState state = GameState.WAITING;
    private GameRules activeRules;
    private int countdownRemaining;
    private long elapsedActiveTicks;
    private int elapsedMatchSeconds;
    private int endingRemainingSeconds;

    public GameSession(
            Arena arena,
            GameDefinition definition,
            Minigame minigame,
            PlayerStateService playerStates,
            MessageService messages,
            Logger logger,
            int endingDelaySeconds,
            boolean enableBossBar,
            boolean enableSidebar
    ) {
        this.arena = Objects.requireNonNull(arena, "arena must not be null");
        this.definition = Objects.requireNonNull(definition, "definition must not be null");
        this.minigame = Objects.requireNonNull(minigame, "minigame must not be null");
        this.playerStates = Objects.requireNonNull(playerStates, "playerStates must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.logger = Objects.requireNonNull(logger, "logger must not be null");
        this.endingDelaySeconds = Math.max(1, endingDelaySeconds);
        this.enableBossBar = enableBossBar;
        this.enableSidebar = enableSidebar;

        this.activeRules = GameRules.LOBBY_SAFE;
        this.sidebar = new SessionSidebar(messages);
        this.bossBar = BossBar.bossBar(
                messages.parse("<gold>" + definition.displayName() + " <gray>- Waiting for players..."),
                1.0f,
                BossBar.Color.YELLOW,
                BossBar.Overlay.PROGRESS
        );

        runSafely("onSessionCreated", () -> minigame.onSessionCreated(this));
    }

    // --- Accessors ---

    public UUID getSessionId() {
        return sessionId;
    }

    public Arena getArena() {
        return arena;
    }

    public GameDefinition getDefinition() {
        return definition;
    }

    public Minigame getMinigame() {
        return minigame;
    }

    public GameState getState() {
        return state;
    }

    public GameRules getActiveRules() {
        return activeRules;
    }

    public void setActiveRules(GameRules rules) {
        this.activeRules = Objects.requireNonNull(rules, "rules must not be null");
    }

    public BlockRollbackTracker getRollbackTracker() {
        return rollbackTracker;
    }

    public MessageService getMessages() {
        return messages;
    }

    public Set<UUID> getParticipants() {
        return Collections.unmodifiableSet(participants);
    }

    public Set<UUID> getAlivePlayers() {
        return Collections.unmodifiableSet(alivePlayers);
    }

    public Set<UUID> getSpectators() {
        return Collections.unmodifiableSet(spectators);
    }

    public int getParticipantCount() {
        return participants.size();
    }

    public int getAliveCount() {
        return alivePlayers.size();
    }

    public boolean containsPlayer(UUID playerId) {
        return participants.contains(playerId);
    }

    public boolean isAlive(UUID playerId) {
        return alivePlayers.contains(playerId);
    }

    public boolean isSpectator(UUID playerId) {
        return spectators.contains(playerId);
    }

    public int getCountdownRemaining() {
        return countdownRemaining;
    }

    public int getElapsedMatchSeconds() {
        return elapsedMatchSeconds;
    }

    /** Returns remaining seconds if the game has a time limit, or {@code -1} if unlimited. */
    public int getRemainingMatchSeconds() {
        int maxDuration = definition.maxDurationSeconds();
        if (maxDuration <= 0) {
            return -1;
        }
        return Math.max(0, maxDuration - elapsedMatchSeconds);
    }

    public List<Player> getOnlineParticipants() {
        return resolveOnline(participants);
    }

    public List<Player> getOnlineAlivePlayers() {
        return resolveOnline(alivePlayers);
    }

    public List<Player> getOnlineSpectators() {
        return resolveOnline(spectators);
    }

    // --- Score API ---

    public int getScore(UUID playerId) {
        return scores.getOrDefault(playerId, 0);
    }

    public void setScore(UUID playerId, int score) {
        scores.put(playerId, score);
    }

    public int addScore(UUID playerId, int delta) {
        int updated = scores.getOrDefault(playerId, 0) + delta;
        scores.put(playerId, updated);
        return updated;
    }

    public Map<UUID, Integer> getScores() {
        return Collections.unmodifiableMap(scores);
    }

    // --- Membership ---

    boolean addPlayer(Player player) {
        if (!state.isJoinable()) {
            messages.send(player, "<red>That arena is currently in progress (" + state.name() + ").");
            return false;
        }
        if (participants.size() >= arena.getMaxPlayers()) {
            messages.send(player, "<red>Arena <white>" + arena.getDisplayName() + "<red> is full!");
            return false;
        }
        Location lobbyLoc = arena.getLobbySpawn().flatMap(SpawnPoint::toLocation).orElse(null);
        if (lobbyLoc == null) {
            messages.send(player, "<red>Arena <white>" + arena.getId() + "<red> does not have a valid lobby spawn.");
            return false;
        }

        playerStates.captureIfAbsent(player);
        playerStates.prepareForSession(player, GameMode.ADVENTURE);
        player.teleport(lobbyLoc);

        participants.add(player.getUniqueId());
        scores.put(player.getUniqueId(), 0);
        if (enableBossBar) {
            player.showBossBar(bossBar);
        }

        broadcast("<white>" + player.getName() + " <gray>joined <gold>" + arena.getDisplayName()
                + " <dark_gray>(<aqua>" + participants.size() + "<dark_gray>/<aqua>" + arena.getMaxPlayers() + "<dark_gray>)");
        runSafely("onPlayerJoin", () -> minigame.onPlayerJoin(this, player));

        if (state == GameState.WAITING && participants.size() >= arena.getMinPlayers()) {
            beginCountdown();
        }
        refreshUi();
        return true;
    }

    void removePlayer(Player player, boolean silent) {
        UUID uuid = player.getUniqueId();
        if (!participants.remove(uuid)) {
            return;
        }
        alivePlayers.remove(uuid);
        spectators.remove(uuid);

        if (enableBossBar) {
            player.hideBossBar(bossBar);
        }
        sidebar.remove(player);
        playerStates.restore(player);

        runSafely("onPlayerLeave", () -> minigame.onPlayerLeave(this, player));

        if (!silent) {
            broadcast("<white>" + player.getName() + " <gray>left the game <dark_gray>(<aqua>"
                    + participants.size() + "<dark_gray>/<aqua>" + arena.getMaxPlayers() + "<dark_gray>)");
        }

        if (state == GameState.STARTING && participants.size() < arena.getMinPlayers()) {
            cancelCountdown();
        } else if (state == GameState.ACTIVE && participants.isEmpty()) {
            end(GameResult.aborted("All players left the match."));
        }
        refreshUi();
    }

    /**
     * Marks a player as eliminated, switches them to spectator mode, and moves them to spectator spawn.
     */
    public void eliminate(Player player, String reason) {
        UUID uuid = player.getUniqueId();
        if (!alivePlayers.remove(uuid)) {
            return;
        }
        spectators.add(uuid);
        playerStates.prepareForSession(player, GameMode.SPECTATOR);

        Location spectatorLoc = arena.getSpectatorSpawn()
                .or(arena::getLobbySpawn)
                .flatMap(SpawnPoint::toLocation)
                .orElse(null);
        if (spectatorLoc != null) {
            player.teleport(spectatorLoc);
        }

        messages.sendTitle(
                player,
                "<red><bold>ELIMINATED</bold></red>",
                "<gray>" + (reason == null ? "" : reason),
                Duration.ofMillis(200),
                Duration.ofSeconds(2),
                Duration.ofMillis(400)
        );
        broadcast("<red>" + player.getName() + " <gray>was eliminated"
                + (reason != null && !reason.isBlank() ? " <dark_gray>(" + reason + ")" : "") + ".");
        refreshUi();
    }

    // --- State machine transitions ---

    public boolean forceStart() {
        if (state != GameState.WAITING && state != GameState.STARTING) {
            return false;
        }
        if (participants.isEmpty()) {
            return false;
        }
        startMatch();
        return true;
    }

    public void forceStop(String reason) {
        if (state == GameState.WAITING) {
            for (Player player : getOnlineParticipants()) {
                removePlayer(player, true);
            }
            return;
        }
        end(GameResult.aborted(reason == null ? "Stopped by an administrator." : reason));
    }

    private void beginCountdown() {
        state = GameState.STARTING;
        countdownRemaining = definition.countdownSeconds();
        if (countdownRemaining <= 0) {
            startMatch();
            return;
        }
        broadcast("<yellow>Enough players joined! Starting in <gold><bold>" + countdownRemaining + "s</bold></gold>...");
        playSound(Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.0f);
        refreshUi();
    }

    private void cancelCountdown() {
        state = GameState.WAITING;
        countdownRemaining = 0;
        broadcast("<red>Countdown cancelled — waiting for at least <yellow>" + arena.getMinPlayers() + " <red>players.");
        playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.7f);
        refreshUi();
    }

    private void startMatch() {
        List<SpawnPoint> spawns = arena.getGameSpawns();
        if (spawns.isEmpty()) {
            broadcast("<red>Cannot start match: arena has no game spawns configured.");
            state = GameState.WAITING;
            return;
        }

        state = GameState.ACTIVE;
        activeRules = definition.defaultRules();
        elapsedActiveTicks = 0L;
        elapsedMatchSeconds = 0;
        rollbackTracker.clear();

        alivePlayers.clear();
        spectators.clear();
        alivePlayers.addAll(participants);

        List<Player> online = getOnlineParticipants();
        for (int i = 0; i < online.size(); i++) {
            Player player = online.get(i);
            playerStates.prepareForSession(player, GameMode.SURVIVAL);
            SpawnPoint spawn = spawns.get(i % spawns.size());
            spawn.toLocation().ifPresent(player::teleport);
        }

        broadcastTitle(
                "<green><bold>" + definition.displayName() + "</bold></green>",
                "<gray>" + definition.description(),
                Duration.ofMillis(200),
                Duration.ofSeconds(2),
                Duration.ofMillis(400)
        );
        playSound(Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
        runSafely("onStart", () -> minigame.onStart(this));
        refreshUi();
    }

    /**
     * Concludes the active match and enters the {@code ENDING} phase before resetting.
     */
    public void end(GameResult result) {
        if (state == GameState.ENDING || state == GameState.RESETTING) {
            return;
        }
        GameResult safeResult = result == null ? GameResult.draw("Match ended", scores) : result;
        state = GameState.ENDING;
        activeRules = GameRules.LOBBY_SAFE;
        endingRemainingSeconds = endingDelaySeconds;

        announceResult(safeResult);
        runSafely("onEnd", () -> minigame.onEnd(this, safeResult));
        refreshUi();
    }

    void resetImmediately() {
        state = GameState.RESETTING;
        runSafely("onReset", () -> minigame.onReset(this));

        if (definition.defaultRules().rollbackBlocksOnReset() || activeRules.rollbackBlocksOnReset()) {
            int restored = rollbackTracker.rollbackAll();
            if (restored > 0) {
                logger.info("Rolled back " + restored + " block(s) in arena '" + arena.getId() + "'.");
            }
        } else {
            rollbackTracker.clear();
        }

        for (Player player : getOnlineParticipants()) {
            if (enableBossBar) {
                player.hideBossBar(bossBar);
            }
            sidebar.remove(player);
            playerStates.restore(player);
        }

        // Discard snapshots for any offline UUIDs still lingering
        for (UUID uuid : participants) {
            if (Bukkit.getPlayer(uuid) == null) {
                playerStates.discardSnapshot(uuid);
            }
        }

        participants.clear();
        alivePlayers.clear();
        spectators.clear();
        scores.clear();
        sidebar.clearAll();
        activeRules = GameRules.LOBBY_SAFE;
        elapsedActiveTicks = 0L;
        elapsedMatchSeconds = 0;
        countdownRemaining = 0;
        endingRemainingSeconds = 0;
        state = GameState.WAITING;
    }

    // --- Scheduler hooks (driven centrally by SessionManager) ---

    void tick() {
        if (state == GameState.ACTIVE) {
            elapsedActiveTicks++;
            runSafely("onTick", () -> minigame.onTick(this, elapsedActiveTicks));
        }
    }

    /**
     * Called once per second by {@link SessionManager}.
     *
     * @return {@code true} if the session just completed a reset cycle and is now empty/idle
     */
    boolean tickSecond() {
        switch (state) {
            case WAITING -> refreshUi();
            case STARTING -> {
                if (countdownRemaining <= 0) {
                    startMatch();
                    return false;
                }
                if (countdownRemaining <= 5 || countdownRemaining == 10) {
                    broadcast("<yellow>Starting in <gold><bold>" + countdownRemaining + "</bold></gold>...");
                    playSound(Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 1.0f + (5 - Math.min(5, countdownRemaining)) * 0.1f);
                }
                int remaining = countdownRemaining;
                runSafely("onCountdownTick", () -> minigame.onCountdownTick(this, remaining));
                countdownRemaining--;
                refreshUi();
            }
            case ACTIVE -> {
                elapsedMatchSeconds++;
                int remaining = getRemainingMatchSeconds();
                runSafely("onSecond", () -> minigame.onSecond(this, elapsedMatchSeconds, remaining));
                if (definition.maxDurationSeconds() > 0 && remaining <= 0) {
                    end(GameResult.draw("Time limit reached!", scores));
                } else {
                    refreshUi();
                }
            }
            case ENDING -> {
                endingRemainingSeconds--;
                if (endingRemainingSeconds <= 0) {
                    resetImmediately();
                    return true;
                }
                refreshUi();
            }
            case RESETTING -> {
                // Transient state handled synchronously
            }
        }
        return false;
    }

    // --- Broadcast & UI helpers ---

    public void broadcast(String miniMessage) {
        Component comp = messages.prefixed(miniMessage);
        for (Player player : getOnlineParticipants()) {
            player.sendMessage(comp);
        }
    }

    public void broadcastActionBar(String miniMessage) {
        Component comp = messages.parse(miniMessage);
        for (Player player : getOnlineParticipants()) {
            player.sendActionBar(comp);
        }
    }

    public void broadcastTitle(
            String titleMiniMessage,
            String subtitleMiniMessage,
            Duration fadeIn,
            Duration stay,
            Duration fadeOut
    ) {
        for (Player player : getOnlineParticipants()) {
            messages.sendTitle(player, titleMiniMessage, subtitleMiniMessage, fadeIn, stay, fadeOut);
        }
    }

    public void playSound(Sound sound, float volume, float pitch) {
        for (Player player : getOnlineParticipants()) {
            messages.playSound(player, sound, volume, pitch);
        }
    }

    public void refreshUi() {
        if (enableBossBar) {
            updateBossBar();
        }
        if (enableSidebar) {
            for (Player player : getOnlineParticipants()) {
                sidebar.update(this, player);
            }
        }
    }

    private void updateBossBar() {
        switch (state) {
            case WAITING -> {
                bossBar.name(messages.parse("<gold>" + definition.displayName()
                        + " <dark_gray>| <gray>Waiting (<aqua>" + participants.size() + "/" + arena.getMinPlayers() + "<gray>)"));
                bossBar.color(BossBar.Color.BLUE);
                bossBar.progress(Math.min(1.0f, (float) participants.size() / Math.max(1, arena.getMinPlayers())));
            }
            case STARTING -> {
                int total = Math.max(1, definition.countdownSeconds());
                bossBar.name(messages.parse("<yellow>Starting in <gold><bold>" + countdownRemaining + "s</bold></gold>"));
                bossBar.color(BossBar.Color.YELLOW);
                bossBar.progress(Math.max(0.0f, Math.min(1.0f, (float) countdownRemaining / total)));
            }
            case ACTIVE -> {
                int max = definition.maxDurationSeconds();
                if (max > 0) {
                    int remaining = getRemainingMatchSeconds();
                    bossBar.name(messages.parse("<green>" + definition.displayName()
                            + " <dark_gray>| <white>" + (remaining / 60) + ":" + String.format("%02d", remaining % 60)
                            + " <dark_gray>| <gray>Alive: <green>" + alivePlayers.size()));
                    bossBar.color(remaining <= 15 ? BossBar.Color.RED : BossBar.Color.GREEN);
                    bossBar.progress(Math.max(0.0f, Math.min(1.0f, (float) remaining / max)));
                } else {
                    bossBar.name(messages.parse("<green>" + definition.displayName()
                            + " <dark_gray>| <gray>Alive: <green>" + alivePlayers.size()));
                    bossBar.color(BossBar.Color.GREEN);
                    bossBar.progress(1.0f);
                }
            }
            case ENDING -> {
                bossBar.name(messages.parse("<gold><bold>Match Finished!</bold> <gray>Resetting in "
                        + Math.max(0, endingRemainingSeconds) + "s"));
                bossBar.color(BossBar.Color.PURPLE);
                bossBar.progress(Math.max(0.0f, Math.min(1.0f, (float) endingRemainingSeconds / endingDelaySeconds)));
            }
            case RESETTING -> {
                bossBar.name(messages.parse("<gray>Resetting arena..."));
                bossBar.color(BossBar.Color.WHITE);
                bossBar.progress(0.0f);
            }
        }
    }

    private void announceResult(GameResult result) {
        if (result.hasWinners()) {
            String winnerNames = result.winners().stream()
                    .map(uuid -> {
                        Player p = Bukkit.getPlayer(uuid);
                        if (p != null) {
                            return p.getName();
                        }
                        String offlineName = Bukkit.getOfflinePlayer(uuid).getName();
                        return offlineName != null ? offlineName : uuid.toString().substring(0, 8);
                    })
                    .collect(Collectors.joining(", "));
            broadcast("<gold><bold>VICTORY!</bold> <yellow>" + winnerNames + " <gray>- " + result.reason());
            broadcastTitle(
                    "<gold><bold>VICTORY!</bold></gold>",
                    "<yellow>" + winnerNames,
                    Duration.ofMillis(200),
                    Duration.ofSeconds(3),
                    Duration.ofMillis(500)
            );
            playSound(Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.0f);
        } else {
            broadcast("<yellow><bold>GAME OVER</bold> <gray>- " + result.reason());
            broadcastTitle(
                    "<yellow><bold>GAME OVER</bold></yellow>",
                    "<gray>" + result.reason(),
                    Duration.ofMillis(200),
                    Duration.ofSeconds(3),
                    Duration.ofMillis(500)
            );
            playSound(Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 0.8f);
        }
    }

    private List<Player> resolveOnline(Set<UUID> uuids) {
        List<Player> list = new ArrayList<>(uuids.size());
        for (UUID uuid : uuids) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                list.add(player);
            }
        }
        return list;
    }

    void runSafely(String hookName, Runnable action) {
        try {
            action.run();
        } catch (Exception ex) {
            logger.log(Level.SEVERE,
                    "Error in minigame '" + definition.id() + "' hook " + hookName
                            + " (arena=" + arena.getId() + ")",
                    ex);
        }
    }
}
