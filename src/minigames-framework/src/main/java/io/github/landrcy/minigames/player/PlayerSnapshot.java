package io.github.landrcy.minigames.player;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Complete snapshot of a player's survival/hub state captured upon entering a minigame
 * and restored verbatim upon leaving.
 */
public final class PlayerSnapshot {

    private final Location location;
    private final GameMode gameMode;
    private final ItemStack[] storageContents;
    private final ItemStack[] armorContents;
    private final ItemStack offHandItem;
    private final double maxHealth;
    private final double health;
    private final int foodLevel;
    private final float saturation;
    private final float exhaustion;
    private final int level;
    private final float exp;
    private final boolean allowFlight;
    private final boolean flying;
    private final int fireTicks;
    private final List<PotionEffect> potionEffects;

    private PlayerSnapshot(
            Location location,
            GameMode gameMode,
            ItemStack[] storageContents,
            ItemStack[] armorContents,
            ItemStack offHandItem,
            double maxHealth,
            double health,
            int foodLevel,
            float saturation,
            float exhaustion,
            int level,
            float exp,
            boolean allowFlight,
            boolean flying,
            int fireTicks,
            Collection<PotionEffect> potionEffects
    ) {
        this.location = location.clone();
        this.gameMode = gameMode;
        this.storageContents = cloneItems(storageContents);
        this.armorContents = cloneItems(armorContents);
        this.offHandItem = offHandItem == null ? null : offHandItem.clone();
        this.maxHealth = maxHealth;
        this.health = health;
        this.foodLevel = foodLevel;
        this.saturation = saturation;
        this.exhaustion = exhaustion;
        this.level = level;
        this.exp = exp;
        this.allowFlight = allowFlight;
        this.flying = flying;
        this.fireTicks = fireTicks;
        this.potionEffects = new ArrayList<>(potionEffects);
    }

    public static PlayerSnapshot capture(Player player) {
        PlayerInventory inv = player.getInventory();
        AttributeInstance maxHpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        double maxHp = maxHpAttr != null ? maxHpAttr.getBaseValue() : 20.0;

        return new PlayerSnapshot(
                player.getLocation(),
                player.getGameMode(),
                inv.getStorageContents(),
                inv.getArmorContents(),
                inv.getItemInOffHand(),
                maxHp,
                player.getHealth(),
                player.getFoodLevel(),
                player.getSaturation(),
                player.getExhaustion(),
                player.getLevel(),
                player.getExp(),
                player.getAllowFlight(),
                player.isFlying(),
                player.getFireTicks(),
                player.getActivePotionEffects()
        );
    }

    public void restoreTo(Player player, Location fallbackLocation) {
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }

        PlayerInventory inv = player.getInventory();
        inv.clear();
        inv.setStorageContents(cloneItems(storageContents));
        inv.setArmorContents(cloneItems(armorContents));
        inv.setItemInOffHand(offHandItem == null ? null : offHandItem.clone());

        player.setGameMode(gameMode);
        AttributeInstance maxHpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHpAttr != null) {
            maxHpAttr.setBaseValue(maxHealth);
        }
        double effectiveMax = maxHpAttr != null ? maxHpAttr.getValue() : 20.0;
        player.setHealth(Math.max(1.0, Math.min(health, effectiveMax)));
        player.setFoodLevel(foodLevel);
        player.setSaturation(saturation);
        player.setExhaustion(exhaustion);
        player.setLevel(level);
        player.setExp(exp);
        player.setFireTicks(fireTicks);
        player.setFallDistance(0.0f);
        player.setAllowFlight(allowFlight);
        if (allowFlight) {
            player.setFlying(flying);
        } else {
            player.setFlying(false);
        }
        for (PotionEffect effect : potionEffects) {
            player.addPotionEffect(effect);
        }

        Location target = (location.getWorld() != null) ? location : fallbackLocation;
        if (target != null && target.getWorld() != null) {
            player.teleport(target);
        }
        player.updateInventory();
    }

    private static ItemStack[] cloneItems(ItemStack[] source) {
        if (source == null) {
            return new ItemStack[0];
        }
        ItemStack[] copy = new ItemStack[source.length];
        for (int i = 0; i < source.length; i++) {
            copy[i] = source[i] == null ? null : source[i].clone();
        }
        return copy;
    }
}
