package com.techhand.registry;

import com.techhand.TechHandMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TechHandMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TECH_HAND_TAB =
            CREATIVE_MODE_TABS.register("tech_hand_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.techhand"))
                    .icon(() -> new ItemStack(ModItems.TECH_HAND_RIG.get()))
                    .displayItems((parameters, output) -> output.accept(ModItems.TECH_HAND_RIG.get()))
                    .build()
            );

    private ModCreativeTabs() {
    }

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
