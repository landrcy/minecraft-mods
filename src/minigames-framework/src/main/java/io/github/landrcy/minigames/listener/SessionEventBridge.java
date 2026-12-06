package io.github.landrcy.minigames.listener;

import io.github.landrcy.minigames.api.GameRules;
import io.github.landrcy.minigames.api.GameState;
import io.github.landrcy.minigames.arena.ArenaBounds;
import io.github.landrcy.minigames.arena.SpawnPoint;
import io.github.landrcy.minigames.session.GameSession;
import io.github.landrcy.minigames.session.SessionManager;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Single centralized Bukkit/Paper event listener that enforces {@link GameRules} for all
 * players inside a {@link GameSession} and dispatches active gameplay hooks to the session's
 * {@link io.github.landrcy.minigames.api.Minigame}.
 */
public final class SessionEventBridge implements Listener {

    private final SessionManager sessionManager;
    private final Logger logger;

    public SessionEventBridge(SessionManager sessionManager, Logger logger) {
        this.sessionManager = sessionManager;
        this.logger = logger;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        sessionManager.leaveSession(event.getPlayer(), false);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Optional<GameSession> sessionOpt = sessionManager.getSessionByPlayer(victim.getUniqueId());
        if (sessionOpt.isEmpty()) {
            return;
        }
        GameSession session = sessionOpt.get();
        GameRules rules = session.getActiveRules();

        if (session.getState() != GameState.ACTIVE || !session.isAlive(victim.getUniqueId())) {
            event.setCancelled(true);
            return;
        }

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && !rules.allowFallDamage()) {
            event.setCancelled(true);
            return;
        }

        if (event instanceof EntityDamageByEntityEvent byEntity) {
            Player attacker = resolvePlayerAttacker(byEntity.getDamager());
            if (attacker != null) {
                if (!rules.allowPvp()
                        || !session.containsPlayer(attacker.getUniqueId())
                        || !session.isAlive(attacker.getUniqueId())) {
                    event.setCancelled(true);
                    return;
                }
                dispatch(session, "onPlayerPvp", () -> session.getMinigame().onPlayerPvp(session, attacker, victim, byEntity));
                if (event.isCancelled()) {
                    return;
                }
            }
        }

        if (!rules.allowDamage()) {
            event.setCancelled(true);
            return;
        }

        dispatch(session, "onPlayerDamage", () -> session.getMinigame().onPlayerDamage(session, victim, event));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Optional<GameSession> sessionOpt = sessionManager.getSessionByPlayer(victim.getUniqueId());
        if (sessionOpt.isEmpty()) {
            return;
        }
        GameSession session = sessionOpt.get();
        if (session.getActiveRules().keepInventoryOnDeath()) {
            event.setKeepInventory(true);
            event.getDrops().clear();
            event.setKeepLevel(true);
            event.setDroppedExp(0);
        }
        if (session.getState() == GameState.ACTIVE && session.isAlive(victim.getUniqueId())) {
            dispatch(session, "onPlayerDeath", () -> session.getMinigame().onPlayerDeath(session, victim, event));
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Optional<GameSession> sessionOpt = sessionManager.getSessionByPlayer(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            return;
        }
        GameSession session = sessionOpt.get();
        Optional<Location> target = session.getArena().getSpectatorSpawn()
                .or(session.getArena()::getLobbySpawn)
                .flatMap(SpawnPoint::toLocation);
        target.ifPresent(event::setRespawnLocation);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Optional<GameSession> sessionOpt = sessionManager.getSessionByPlayer(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            return;
        }
        GameSession session = sessionOpt.get();
        if (session.getState() != GameState.ACTIVE
                || !session.isAlive(player.getUniqueId())
                || !session.getActiveRules().allowBlockBreak()) {
            event.setCancelled(true);
            return;
        }

        Optional<ArenaBounds> bounds = session.getArena().getBounds();
        if (bounds.isPresent() && !bounds.get().contains(event.getBlock())) {
            event.setCancelled(true);
            return;
        }

        dispatch(session, "onBlockBreak", () -> session.getMinigame().onBlockBreak(session, player, event));
        if (!event.isCancelled() && session.getActiveRules().rollbackBlocksOnReset()) {
            session.getRollbackTracker().recordBeforeChange(event.getBlock());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        Optional<GameSession> sessionOpt = sessionManager.getSessionByPlayer(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            return;
        }
        GameSession session = sessionOpt.get();
        if (session.getState() != GameState.ACTIVE
                || !session.isAlive(player.getUniqueId())
                || !session.getActiveRules().allowBlockPlace()) {
            event.setCancelled(true);
            return;
        }

        Optional<ArenaBounds> bounds = session.getArena().getBounds();
        if (bounds.isPresent() && !bounds.get().contains(event.getBlockPlaced())) {
            event.setCancelled(true);
            return;
        }

        dispatch(session, "onBlockPlace", () -> session.getMinigame().onBlockPlace(session, player, event));
        if (!event.isCancelled() && session.getActiveRules().rollbackBlocksOnReset()) {
            session.getRollbackTracker().recordOriginalState(event.getBlockReplacedState());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        sessionManager.getSessionByPlayer(player.getUniqueId()).ifPresent(session -> {
            if (!session.getActiveRules().allowHunger()) {
                event.setCancelled(true);
                player.setFoodLevel(20);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHealthRegen(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (event.getRegainReason() != EntityRegainHealthEvent.RegainReason.SATIATED
                && event.getRegainReason() != EntityRegainHealthEvent.RegainReason.REGEN) {
            return;
        }
        sessionManager.getSessionByPlayer(player.getUniqueId()).ifPresent(session -> {
            if (!session.getActiveRules().allowNaturalRegen()) {
                event.setCancelled(true);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemDrop(PlayerDropItemEvent event) {
        sessionManager.getSessionByPlayer(event.getPlayer().getUniqueId()).ifPresent(session -> {
            if (!session.getActiveRules().allowItemDrop()) {
                event.setCancelled(true);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        sessionManager.getSessionByPlayer(player.getUniqueId()).ifPresent(session -> {
            if (!session.getActiveRules().allowItemPickup()) {
                event.setCancelled(true);
            }
        });
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        Player player = event.getPlayer();
        Optional<GameSession> sessionOpt = sessionManager.getSessionByPlayer(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            return;
        }
        GameSession session = sessionOpt.get();
        if (session.getState() != GameState.ACTIVE || !session.isAlive(player.getUniqueId())) {
            return;
        }

        if (session.getActiveRules().lockPlayersInBounds()) {
            Optional<ArenaBounds> boundsOpt = session.getArena().getBounds();
            if (boundsOpt.isPresent() && !boundsOpt.get().contains(event.getTo())) {
                event.setTo(event.getFrom());
                return;
            }
        }

        dispatch(session, "onPlayerMove", () -> session.getMinigame().onPlayerMove(session, player, event));
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Optional<GameSession> sessionOpt = sessionManager.getSessionByPlayer(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            return;
        }
        GameSession session = sessionOpt.get();
        if (session.getState() != GameState.ACTIVE || !session.isAlive(player.getUniqueId())) {
            return;
        }
        dispatch(session, "onPlayerInteract", () -> session.getMinigame().onPlayerInteract(session, player, event));
    }

    private Player resolvePlayerAttacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    private void dispatch(GameSession session, String hookName, Runnable action) {
        try {
            action.run();
        } catch (Exception ex) {
            logger.log(Level.SEVERE,
                    "Error in minigame '" + session.getDefinition().id() + "' event hook " + hookName
                            + " (arena=" + session.getArena().getId() + ")",
                    ex);
        }
    }
}
