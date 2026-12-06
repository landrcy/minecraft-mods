package io.github.landrcy.minigames.api;

import io.github.landrcy.minigames.arena.Arena;
import io.github.landrcy.minigames.session.GameSession;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.List;
import java.util.Objects;

/**
 * Convenience base class providing safe no-op defaults for {@link Minigame}.
 * <p>
 * New minigames should extend this class and override only the hooks they need.
 */
public abstract class AbstractMinigame implements Minigame {

    private final GameDefinition definition;
    private final Arena arena;

    protected AbstractMinigame(GameDefinition definition, Arena arena) {
        this.definition = Objects.requireNonNull(definition, "definition must not be null");
        this.arena = Objects.requireNonNull(arena, "arena must not be null");
    }

    @Override
    public final GameDefinition getDefinition() {
        return definition;
    }

    public final Arena getArena() {
        return arena;
    }

    @Override
    public void onSessionCreated(GameSession session) {
        // Optional hook
    }

    @Override
    public void onPlayerJoin(GameSession session, Player player) {
        // Optional hook
    }

    @Override
    public void onPlayerLeave(GameSession session, Player player) {
        // Optional hook
    }

    @Override
    public void onCountdownTick(GameSession session, int secondsRemaining) {
        // Optional hook
    }

    @Override
    public void onStart(GameSession session) {
        // Optional hook
    }

    @Override
    public void onTick(GameSession session, long elapsedTicks) {
        // Optional hook
    }

    @Override
    public void onSecond(GameSession session, int elapsedSeconds, int remainingSeconds) {
        // Optional hook
    }

    @Override
    public void onEnd(GameSession session, GameResult result) {
        // Optional hook
    }

    @Override
    public void onReset(GameSession session) {
        // Optional hook
    }

    @Override
    public void onPlayerDamage(GameSession session, Player victim, EntityDamageEvent event) {
        // Optional hook
    }

    @Override
    public void onPlayerPvp(GameSession session, Player attacker, Player victim, EntityDamageByEntityEvent event) {
        // Optional hook
    }

    @Override
    public void onPlayerDeath(GameSession session, Player victim, PlayerDeathEvent event) {
        // Optional hook
    }

    @Override
    public void onBlockBreak(GameSession session, Player player, BlockBreakEvent event) {
        // Optional hook
    }

    @Override
    public void onBlockPlace(GameSession session, Player player, BlockPlaceEvent event) {
        // Optional hook
    }

    @Override
    public void onPlayerMove(GameSession session, Player player, PlayerMoveEvent event) {
        // Optional hook
    }

    @Override
    public void onPlayerInteract(GameSession session, Player player, PlayerInteractEvent event) {
        // Optional hook
    }

    @Override
    public List<Component> getCustomSidebarLines(GameSession session, Player viewer) {
        return List.of();
    }
}
