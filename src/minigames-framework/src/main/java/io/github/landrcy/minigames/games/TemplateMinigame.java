package io.github.landrcy.minigames.games;

import io.github.landrcy.minigames.api.AbstractMinigame;
import io.github.landrcy.minigames.api.GameDefinition;
import io.github.landrcy.minigames.api.GameResult;
import io.github.landrcy.minigames.api.GameRules;
import io.github.landrcy.minigames.arena.Arena;
import io.github.landrcy.minigames.session.GameSession;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;

import java.util.List;

/**
 * Minimal reference minigame registered under id {@code "template"}.
 * <p>
 * Use this class as a starting blueprint when implementing real minigames (Spleef, BedWars,
 * Hide &amp; Seek, Duels, etc.) and to verify arena setup end-to-end.
 */
public final class TemplateMinigame extends AbstractMinigame {

    public static final GameDefinition DEFINITION = GameDefinition.builder("template", "Template Sandbox")
            .description("Reference minigame verifying the framework lifecycle and block rollback.")
            .icon(Material.COMMAND_BLOCK)
            .players(1, 16)
            .countdownSeconds(5)
            .maxDurationSeconds(60)
            .defaultRules(GameRules.builder()
                    .allowDamage(false)
                    .allowPvp(false)
                    .allowBlockBreak(true)
                    .allowBlockPlace(true)
                    .rollbackBlocksOnReset(true)
                    .build())
            .build();

    public TemplateMinigame(GameDefinition definition, Arena arena) {
        super(definition, arena);
    }

    @Override
    public void onStart(GameSession session) {
        session.broadcast("<green>Template match started! Break/place blocks to test automatic arena rollback.");
    }

    @Override
    public void onBlockBreak(GameSession session, Player player, BlockBreakEvent event) {
        int score = session.addScore(player.getUniqueId(), 1);
        session.getMessages().sendActionBar(player, "<gold>Blocks broken: <yellow>" + score);
    }

    @Override
    public void onSecond(GameSession session, int elapsedSeconds, int remainingSeconds) {
        if (remainingSeconds == 10) {
            session.broadcast("<yellow>10 seconds remaining!");
        }
    }

    @Override
    public void onEnd(GameSession session, GameResult result) {
        session.broadcast("<gray>Template match complete — arena blocks will now roll back automatically.");
    }

    @Override
    public List<Component> getCustomSidebarLines(GameSession session, Player viewer) {
        return List.of(
                session.getMessages().parse("<gray>Your Score: <gold>" + session.getScore(viewer.getUniqueId()))
        );
    }
}
