package io.github.landrcy.minigames.player;

import io.github.landrcy.minigames.arena.SpawnPoint;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages player state snapshots and clean state resets when entering or leaving minigames.
 */
public final class PlayerStateService {

    private final Map<UUID, PlayerSnapshot> snapshots = new HashMap<>();
    private SpawnPoint fallbackLobby;

    public void setFallbackLobby(SpawnPoint fallbackLobby) {
        this.fallbackLobby = fallbackLobby;
    }

    public void captureIfAbsent(Player player) {
        snapshots.computeIfAbsent(player.getUniqueId(), ignored -> PlayerSnapshot.capture(player));
    }

    public boolean hasSnapshot(UUID playerId) {
        return snapshots.containsKey(playerId);
    }

    public void prepareForSession(Player player, GameMode gameMode) {
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.getInventory().setItemInOffHand(null);

        AttributeInstance maxHpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHpAttr != null) {
            maxHpAttr.setBaseValue(20.0);
        }
        double effectiveMax = maxHpAttr != null ? maxHpAttr.getValue() : 20.0;
        player.setHealth(effectiveMax);
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        player.setExhaustion(0.0f);
        player.setLevel(0);
        player.setExp(0.0f);
        player.setFireTicks(0);
        player.setFallDistance(0.0f);
        player.setGameMode(gameMode);
        boolean canFly = gameMode == GameMode.CREATIVE || gameMode == GameMode.SPECTATOR;
        player.setAllowFlight(canFly);
        player.setFlying(gameMode == GameMode.SPECTATOR);
        player.updateInventory();
    }

    public void restore(Player player) {
        PlayerSnapshot snapshot = snapshots.remove(player.getUniqueId());
        if (snapshot == null) {
            return;
        }
        Location fallback = Optional.ofNullable(fallbackLobby)
                .flatMap(SpawnPoint::toLocation)
                .orElseGet(() -> Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().getFirst().getSpawnLocation());
        snapshot.restoreTo(player, fallback);
        player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    public void discardSnapshot(UUID playerId) {
        snapshots.remove(playerId);
    }
}
