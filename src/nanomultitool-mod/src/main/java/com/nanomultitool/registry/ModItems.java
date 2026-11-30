package com.nanomultitool.registry;

import com.nanomultitool.NanoMultiToolMod;
import com.nanomultitool.item.MegaModuleItem;
import com.nanomultitool.item.NanoMultiToolItem;
import com.nanomultitool.item.ToolForm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NanoMultiToolMod.MOD_ID);

    public static final DeferredItem<NanoMultiToolItem> NANO_MULTITOOL = ITEMS.register("nano_multitool", () ->
            new NanoMultiToolItem(new Item.Properties().stacksTo(1).durability(4096).fireResistant().rarity(Rarity.EPIC)));

    public static final DeferredItem<Item> NANO_OVERDRIVE_CORE = ITEMS.register("nano_overdrive_core", () ->
            new Item(new Item.Properties().stacksTo(16).fireResistant().rarity(Rarity.RARE)));

    public static final DeferredItem<MegaModuleItem> MEGA_PICKAXE_MODULE = ITEMS.register("mega_pickaxe_module", () ->
            new MegaModuleItem(ToolForm.PICKAXE, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));

    public static final DeferredItem<MegaModuleItem> MEGA_SHOVEL_MODULE = ITEMS.register("mega_shovel_module", () ->
            new MegaModuleItem(ToolForm.SHOVEL, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));

    public static final DeferredItem<MegaModuleItem> MEGA_AXE_MODULE = ITEMS.register("mega_axe_module", () ->
            new MegaModuleItem(ToolForm.AXE, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));

    public static final DeferredItem<MegaModuleItem> MEGA_SWORD_MODULE = ITEMS.register("mega_sword_module", () ->
            new MegaModuleItem(ToolForm.SWORD, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));

    public static final DeferredItem<MegaModuleItem> MEGA_BOW_MODULE = ITEMS.register("mega_bow_module", () ->
            new MegaModuleItem(ToolForm.BOW, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));

    private ModItems() {
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
