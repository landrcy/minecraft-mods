package com.airsteppers.registry;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.item.AirSteppersItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AirSteppersMod.MOD_ID);

    public static final DeferredItem<AirSteppersItem> AIR_STEPPERS = ITEMS.register("air_steppers", () ->
            new AirSteppersItem(
                    ModArmorMaterials.AIR_STEPPERS,
                    new Item.Properties()
                            .stacksTo(1)
                            .durability(960)
                            .rarity(Rarity.EPIC)
            )
    );

    private ModItems() {
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
