package io.github.landrcy.minigames.session;

import io.github.landrcy.minigames.api.GameState;
import io.github.landrcy.minigames.ui.MessageService;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player Adventure scoreboard sidebar rendered natively for vanilla clients.
 */
public final class SessionSidebar {

    private static final String OBJECTIVE_NAME = "mg_sidebar";
    private static final int MAX_LINES = 15;

    private final MessageService messages;
    private final Map<UUID, Scoreboard> playerBoards = new HashMap<>();

    public SessionSidebar(MessageService messages) {
        this.messages = messages;
    }

    public void update(GameSession session, Player player) {
        Scoreboard board = playerBoards.computeIfAbsent(player.getUniqueId(), ignored -> {
            Scoreboard created = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective obj = created.registerNewObjective(
                    OBJECTIVE_NAME,
                    Criteria.DUMMY,
                    messages.parse("<gradient:#ffaa00:#ff5555><bold>" + session.getDefinition().displayName() + "</bold></gradient>")
            );
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            return created;
        });

        Objective objective = board.getObjective(OBJECTIVE_NAME);
        if (objective == null) {
            objective = board.registerNewObjective(
                    OBJECTIVE_NAME,
                    Criteria.DUMMY,
                    messages.parse("<gradient:#ffaa00:#ff5555><bold>" + session.getDefinition().displayName() + "</bold></gradient>")
            );
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        }

        // Clear stale entries before writing updated lines
        for (String entry : List.copyOf(board.getEntries())) {
            board.resetScores(entry);
        }

        List<Component> lines = buildLines(session, player);
        int count = Math.min(lines.size(), MAX_LINES);
        for (int i = 0; i < count; i++) {
            Score score = objective.getScore("mg_line_" + i);
            score.setScore(count - i);
            score.customName(lines.get(i));
            score.numberFormat(NumberFormat.blank());
        }

        if (player.getScoreboard() != board) {
            player.setScoreboard(board);
        }
    }

    public void remove(Player player) {
        playerBoards.remove(player.getUniqueId());
        if (player.isOnline()) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    public void clearAll() {
        for (UUID uuid : List.copyOf(playerBoards.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            }
        }
        playerBoards.clear();
    }

    private List<Component> buildLines(GameSession session, Player viewer) {
        List<Component> lines = new ArrayList<>();
        lines.add(messages.parse("<dark_gray>--------------------"));
        lines.add(messages.parse("<gray>Arena: <white>" + session.getArena().getDisplayName()));
        lines.add(messages.parse("<gray>State: " + formatState(session.getState())));

        if (session.getState() == GameState.ACTIVE) {
            lines.add(messages.parse("<gray>Alive: <green>" + session.getAliveCount()
                    + "<dark_gray>/<gray>" + session.getParticipantCount()));
            int remaining = session.getRemainingMatchSeconds();
            if (remaining >= 0) {
                lines.add(messages.parse("<gray>Time: <yellow>" + formatTime(remaining)));
            } else {
                lines.add(messages.parse("<gray>Elapsed: <yellow>" + formatTime(session.getElapsedMatchSeconds())));
            }
        } else if (session.getState() == GameState.STARTING) {
            lines.add(messages.parse("<gray>Players: <aqua>" + session.getParticipantCount()
                    + "<dark_gray>/<aqua>" + session.getArena().getMaxPlayers()));
            lines.add(messages.parse("<gray>Starting in: <yellow>" + session.getCountdownRemaining() + "s"));
        } else {
            lines.add(messages.parse("<gray>Players: <aqua>" + session.getParticipantCount()
                    + "<dark_gray>/<aqua>" + session.getArena().getMaxPlayers()));
            lines.add(messages.parse("<gray>Need: <yellow>" + session.getArena().getMinPlayers() + " players"));
        }

        List<Component> custom = session.getMinigame().getCustomSidebarLines(session, viewer);
        if (custom != null && !custom.isEmpty()) {
            lines.add(Component.empty());
            lines.addAll(custom);
        }

        lines.add(messages.parse("<dark_gray>--------------------"));
        return lines;
    }

    private static String formatState(GameState state) {
        return switch (state) {
            case WAITING -> "<green>Waiting";
            case STARTING -> "<yellow>Starting";
            case ACTIVE -> "<red>In Progress";
            case ENDING -> "<gold>Ending";
            case RESETTING -> "<gray>Resetting";
        };
    }

    private static String formatTime(int totalSeconds) {
        int mins = Math.max(0, totalSeconds) / 60;
        int secs = Math.max(0, totalSeconds) % 60;
        return String.format("%d:%02d", mins, secs);
    }
}
