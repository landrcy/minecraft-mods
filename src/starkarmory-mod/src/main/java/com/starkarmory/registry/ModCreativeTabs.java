package com.starkarmory.registry;

import com.starkarmory.StarkArmoryMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, StarkArmoryMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> STARK_ARMORY_TAB = CREATIVE_TABS.register("main",
            () -> CreativeModeTab.builder()
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .title(Component.translatable("itemGroup." + StarkArmoryMod.MOD_ID + ".main"))
                    .icon(() -> ModItems.MARK85_ARC_HOUSING.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(ModItems.MARK46_HELMET.get());
                        output.accept(ModItems.MARK46_CHESTPLATE.get());
                        output.accept(ModItems.MARK46_LEGGINGS.get());
                        output.accept(ModItems.MARK46_BOOTS.get());
                        output.accept(ModItems.MARK50_ARC_HOUSING.get());
                        output.accept(ModItems.MARK85_ARC_HOUSING.get());
                        output.accept(ModItems.SUIT_DISPLAY_STAND_ITEM.get());
                        output.accept(ModItems.ARC_REACTOR_CORE.get());
                        output.accept(ModItems.GOLD_TITANIUM_INGOT.get());
                    })
                    .build());

    private ModCreativeTabs() {}
}
