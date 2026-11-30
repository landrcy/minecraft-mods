package com.nanomultitool.registry;

import com.nanomultitool.NanoMultiToolMod;
import com.nanomultitool.item.NanoMultiToolItem;
import com.nanomultitool.item.ToolForm;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, NanoMultiToolMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB =
            CREATIVE_TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.nanomultitool.main"))
                    .icon(() -> ModItems.NANO_MULTITOOL.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(ModItems.NANO_MULTITOOL.get());
                        ItemStack allMega = ModItems.NANO_MULTITOOL.get().getDefaultInstance();
                        NanoMultiToolItem.setMegaMask(allMega, ToolForm.ALL_MEGA_MASK);
                        output.accept(allMega);
                        output.accept(ModItems.NANO_OVERDRIVE_CORE.get());
                        output.accept(ModItems.MEGA_PICKAXE_MODULE.get());
                        output.accept(ModItems.MEGA_SHOVEL_MODULE.get());
                        output.accept(ModItems.MEGA_AXE_MODULE.get());
                        output.accept(ModItems.MEGA_SWORD_MODULE.get());
                        output.accept(ModItems.MEGA_BOW_MODULE.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }

    public static void register(IEventBus eventBus) {
        CREATIVE_TABS.register(eventBus);
    }
}
