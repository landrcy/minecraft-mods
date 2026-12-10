package com.starkarmory.suit;

import com.starkarmory.StarkArmoryMod;
import com.starkarmory.registry.ModItems;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * Defines all 3 Fisk's Superheroes 2.4.0 Iron Man suits with faithful tier stats,
 * weapon specs, and texture identifiers.
 */
public enum SuitType {
    NONE(
            "none", "None", 0, false,
            0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f,
            0, 0.0f, 0.0f
    ),
    MARK46(
            "mark46", "Iron Man (Mark 46)", 7, false,
            0.948f, 8.0f, 0.0f, 0.0f, 1.0f, 8.0f, 0.0f,
            30, 12.0f, 0.0f
    ),
    MARK50(
            "mark50", "Iron Man (Mark 50)", 8, true,
            0.960f, 8.5f, 2.0f, 1.5f, 0.5f, 8.0f, 0.10f,
            15, 10.5f, 100.0f
    ),
    MARK85(
            "mark85", "Iron Man (Mark 85)", 8, true,
            0.960f, 8.5f, 2.0f, 1.5f, 0.5f, 8.0f, 0.10f,
            40, 7.0f, 80.0f
    );

    public final String id;
    public final String displayName;
    public final int tier;
    public final boolean nanotech;
    public final float damageReduction;
    public final float punchDamageBonus;
    public final float bladeExtraDamage;
    public final float weaponDamageBonus;
    public final float jumpBonus;
    public final float fallResistance;
    public final float sprintSpeedBonus;
    public final int primaryCooldownTicks;
    public final float primaryDamage;
    public final float maxShieldHealth;

    SuitType(
            String id, String displayName, int tier, boolean nanotech,
            float damageReduction, float punchDamageBonus, float bladeExtraDamage,
            float weaponDamageBonus, float jumpBonus, float fallResistance, float sprintSpeedBonus,
            int primaryCooldownTicks, float primaryDamage, float maxShieldHealth
    ) {
        this.id = id;
        this.displayName = displayName;
        this.tier = tier;
        this.nanotech = nanotech;
        this.damageReduction = damageReduction;
        this.punchDamageBonus = punchDamageBonus;
        this.bladeExtraDamage = bladeExtraDamage;
        this.weaponDamageBonus = weaponDamageBonus;
        this.jumpBonus = jumpBonus;
        this.fallResistance = fallResistance;
        this.sprintSpeedBonus = sprintSpeedBonus;
        this.primaryCooldownTicks = primaryCooldownTicks;
        this.primaryDamage = primaryDamage;
        this.maxShieldHealth = maxShieldHealth;
    }

    public Identifier baseTexture() {
        return Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "textures/entity/iron_man_" + id + ".png");
    }

    public Identifier glowTexture() {
        return Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "textures/entity/iron_man_" + id + "_glow.png");
    }

    public static SuitType fromOrdinal(int ord) {
        SuitType[] vals = values();
        return (ord >= 0 && ord < vals.length) ? vals[ord] : NONE;
    }

    public static SuitType fromId(String id) {
        for (SuitType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return NONE;
    }

    /**
     * Detects which Iron Man suit a player currently has equipped:
     * - Mark 50 / Mark 85: single-slot Arc Reactor Chest Housing in CHEST slot
     * - Mark 46: full 4-piece mechanical armor set (Helmet + Chestplate + Leggings + Boots)
     */
    public static SuitType detectEquipped(Player player) {
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.is(ModItems.MARK85_ARC_HOUSING.get())) {
            return MARK85;
        }
        if (chest.is(ModItems.MARK50_ARC_HOUSING.get())) {
            return MARK50;
        }
        if (player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.MARK46_HELMET.get())
                && chest.is(ModItems.MARK46_CHESTPLATE.get())
                && player.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.MARK46_LEGGINGS.get())
                && player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.MARK46_BOOTS.get())) {
            return MARK46;
        }
        return NONE;
    }

    public static boolean hasAnyMark46Piece(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.MARK46_HELMET.get())
                || player.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.MARK46_CHESTPLATE.get())
                || player.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.MARK46_LEGGINGS.get())
                || player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.MARK46_BOOTS.get());
    }
}
