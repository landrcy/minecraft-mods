package com.techhand.registry;

import com.techhand.TechHandMod;
import com.techhand.item.TechHandRigItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TechHandMod.MOD_ID);

    public static final DeferredItem<TechHandRigItem> TECH_HAND_RIG = ITEMS.register("tech_hand_rig", () ->
            new TechHandRigItem(
                    ModArmorMaterials.CYBERNETIC,
                    ArmorItem.Type.CHESTPLATE,
                    new Item.Properties()
                            .durability(ArmorItem.Type.CHESTPLATE.getDurability(24))
                            .rarity(Rarity.RARE)
            )
    );

    private ModItems() {
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
