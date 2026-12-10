package com.starkarmory.registry;

import com.starkarmory.StarkArmoryMod;
import com.starkarmory.item.StarkSuitItem;
import com.starkarmory.suit.SuitType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, StarkArmoryMod.MOD_ID);

    // ---- IRON MAN MARK 46 (4-Piece Mechanical Armor Set) ----
    public static final RegistryObject<Item> MARK46_HELMET = ITEMS.register("mark46_helmet",
            () -> new StarkSuitItem(SuitType.MARK46, false, new Item.Properties()
                    .setId(ITEMS.key("mark46_helmet"))
                    .rarity(Rarity.RARE)
                    .fireResistant()
                    .humanoidArmor(ModArmorMaterials.MARK46, ArmorType.HELMET)));

    public static final RegistryObject<Item> MARK46_CHESTPLATE = ITEMS.register("mark46_chestplate",
            () -> new StarkSuitItem(SuitType.MARK46, false, new Item.Properties()
                    .setId(ITEMS.key("mark46_chestplate"))
                    .rarity(Rarity.RARE)
                    .fireResistant()
                    .humanoidArmor(ModArmorMaterials.MARK46, ArmorType.CHESTPLATE)));

    public static final RegistryObject<Item> MARK46_LEGGINGS = ITEMS.register("mark46_leggings",
            () -> new StarkSuitItem(SuitType.MARK46, false, new Item.Properties()
                    .setId(ITEMS.key("mark46_leggings"))
                    .rarity(Rarity.RARE)
                    .fireResistant()
                    .humanoidArmor(ModArmorMaterials.MARK46, ArmorType.LEGGINGS)));

    public static final RegistryObject<Item> MARK46_BOOTS = ITEMS.register("mark46_boots",
            () -> new StarkSuitItem(SuitType.MARK46, false, new Item.Properties()
                    .setId(ITEMS.key("mark46_boots"))
                    .rarity(Rarity.RARE)
                    .fireResistant()
                    .humanoidArmor(ModArmorMaterials.MARK46, ArmorType.BOOTS)));

    // ---- IRON MAN MARK 50 & MARK 85 (Single-Slot Nanotech Arc Reactor Chest Housings) ----
    public static final RegistryObject<Item> MARK50_ARC_HOUSING = ITEMS.register("mark50_arc_housing",
            () -> new StarkSuitItem(SuitType.MARK50, true, new Item.Properties()
                    .setId(ITEMS.key("mark50_arc_housing"))
                    .rarity(Rarity.EPIC)
                    .fireResistant()
                    .humanoidArmor(ModArmorMaterials.NANOTECH, ArmorType.CHESTPLATE)));

    public static final RegistryObject<Item> MARK85_ARC_HOUSING = ITEMS.register("mark85_arc_housing",
            () -> new StarkSuitItem(SuitType.MARK85, true, new Item.Properties()
                    .setId(ITEMS.key("mark85_arc_housing"))
                    .rarity(Rarity.EPIC)
                    .fireResistant()
                    .humanoidArmor(ModArmorMaterials.NANOTECH, ArmorType.CHESTPLATE)));

    // ---- CRAFTING INGREDIENTS & HALL OF ARMOR BLOCK ITEM ----
    public static final RegistryObject<Item> ARC_REACTOR_CORE = ITEMS.register("arc_reactor_core",
            () -> new Item(new Item.Properties()
                    .setId(ITEMS.key("arc_reactor_core"))
                    .rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<Item> GOLD_TITANIUM_INGOT = ITEMS.register("gold_titanium_ingot",
            () -> new Item(new Item.Properties()
                    .setId(ITEMS.key("gold_titanium_ingot"))));

    public static final RegistryObject<Item> SUIT_DISPLAY_STAND_ITEM = ITEMS.register("suit_display_stand",
            () -> new BlockItem(ModBlocks.SUIT_DISPLAY_STAND.get(),
                    new Item.Properties().setId(ITEMS.key("suit_display_stand")).rarity(Rarity.UNCOMMON)));

    private ModItems() {}
}
