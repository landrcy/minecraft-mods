package com.starkarmory.registry;

import com.starkarmory.StarkArmoryMod;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

import java.util.EnumMap;
import java.util.Map;

/**
 * Custom Stark ArmorMaterials pointing to the transparent equipment asset
 * (`starkarmory:invisible`) so our articulated 3D Blockbench suit layer owns rendering cleanly.
 */
public final class ModArmorMaterials {
    public static final ResourceKey<EquipmentAsset> INVISIBLE_ASSET = ResourceKey.create(
            EquipmentAssets.ROOT_ID,
            Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "invisible")
    );

    public static final ArmorMaterial MARK46 = new ArmorMaterial(
            120,
            defenseMap(4, 9, 7, 4),
            18,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            3.5f,
            0.15f,
            ItemTags.REPAIRS_IRON_ARMOR,
            INVISIBLE_ASSET
    );

    public static final ArmorMaterial NANOTECH = new ArmorMaterial(
            240,
            defenseMap(5, 10, 8, 5),
            22,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            4.0f,
            0.25f,
            ItemTags.REPAIRS_DIAMOND_ARMOR,
            INVISIBLE_ASSET
    );

    private static Map<ArmorType, Integer> defenseMap(int boots, int chest, int legs, int helmet) {
        EnumMap<ArmorType, Integer> map = new EnumMap<>(ArmorType.class);
        map.put(ArmorType.BOOTS, boots);
        map.put(ArmorType.LEGGINGS, legs);
        map.put(ArmorType.CHESTPLATE, chest);
        map.put(ArmorType.HELMET, helmet);
        map.put(ArmorType.BODY, chest);
        return map;
    }

    private ModArmorMaterials() {}
}
