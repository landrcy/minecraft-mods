package io.github.landrcy.minigames.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Outcome passed to {@link io.github.landrcy.minigames.session.GameSession#end(GameResult)}
 * when a minigame match concludes.
 */
public record GameResult(
        List<UUID> winners,
        String reason,
        Map<UUID, Integer> finalScores
) {
    public GameResult {
        winners = winners == null ? List.of() : List.copyOf(winners);
        reason = (reason == null || reason.isBlank()) ? "Match finished" : reason;
        finalScores = finalScores == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(finalScores));
    }

    public static GameResult winner(UUID winnerId, String reason, Map<UUID, Integer> scores) {
        return new GameResult(List.of(winnerId), reason, scores);
    }

    public static GameResult winners(List<UUID> winnerIds, String reason, Map<UUID, Integer> scores) {
        return new GameResult(winnerIds, reason, scores);
    }

    public static GameResult draw(String reason, Map<UUID, Integer> scores) {
        return new GameResult(List.of(), reason, scores);
    }

    public static GameResult aborted(String reason) {
        return new GameResult(List.of(), reason, Map.of());
    }

    public boolean hasWinners() {
        return !winners.isEmpty();
    }
}
