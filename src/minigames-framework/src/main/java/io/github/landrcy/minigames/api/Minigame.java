package io.github.landrcy.minigames.api;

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

/**
 * Core contract implemented by every minigame plugged into the framework.
 * <p>
 * Prefer extending {@link AbstractMinigame} so you only override the hooks your game uses.
 */
public interface Minigame {

    /** Returns the static definition for this minigame type. */
    GameDefinition getDefinition();

    // --- Session lifecycle hooks ---

    /** Called once when a session instantiates this minigame. */
    void onSessionCreated(GameSession session);

    /** Called when a player joins the session (during WAITING or STARTING). */
    void onPlayerJoin(GameSession session, Player player);

    /** Called when a player leaves or disconnects from the session. */
    void onPlayerLeave(GameSession session, Player player);

    /** Called once per second during the STARTING countdown. */
    void onCountdownTick(GameSession session, int secondsRemaining);

    /** Called when the match transitions from STARTING to ACTIVE. */
    void onStart(GameSession session);

    /** Called every server tick (20 TPS) while the session is ACTIVE. */
    void onTick(GameSession session, long elapsedTicks);

    /** Called once per second while the session is ACTIVE. */
    void onSecond(GameSession session, int elapsedSeconds, int remainingSeconds);

    /** Called when the match enters ENDING with its final {@link GameResult}. */
    void onEnd(GameSession session, GameResult result);

    /** Called during RESETTING so the minigame can clear entities, tasks, or custom state. */
    void onReset(GameSession session);

    // --- Active gameplay event hooks ---

    /** Called when an alive participant takes non-cancelled damage while ACTIVE. */
    void onPlayerDamage(GameSession session, Player victim, EntityDamageEvent event);

    /** Called when an alive participant damages another alive participant while ACTIVE. */
    void onPlayerPvp(GameSession session, Player attacker, Player victim, EntityDamageByEntityEvent event);

    /** Called when an alive participant dies while ACTIVE. */
    void onPlayerDeath(GameSession session, Player victim, PlayerDeathEvent event);

    /** Called when an alive participant breaks a block while ACTIVE (if permitted by rules). */
    void onBlockBreak(GameSession session, Player player, BlockBreakEvent event);

    /** Called when an alive participant places a block while ACTIVE (if permitted by rules). */
    void onBlockPlace(GameSession session, Player player, BlockPlaceEvent event);

    /** Called when an alive participant moves to a new block coordinate while ACTIVE. */
    void onPlayerMove(GameSession session, Player player, PlayerMoveEvent event);

    /** Called when an alive participant interacts while ACTIVE. */
    void onPlayerInteract(GameSession session, Player player, PlayerInteractEvent event);

    // --- UI customization ---

    /**
     * Optional extra sidebar lines appended below the framework's standard status lines.
     */
    List<Component> getCustomSidebarLines(GameSession session, Player viewer);
}
