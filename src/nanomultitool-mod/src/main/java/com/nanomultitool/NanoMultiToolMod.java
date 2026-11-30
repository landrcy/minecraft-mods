package com.nanomultitool;

import com.nanomultitool.network.ModNetworking;
import com.nanomultitool.registry.ModCreativeTabs;
import com.nanomultitool.registry.ModDataComponents;
import com.nanomultitool.registry.ModEntities;
import com.nanomultitool.registry.ModItems;
import com.nanomultitool.registry.ModParticles;
import com.nanomultitool.registry.ModRecipes;
import com.nanomultitool.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(NanoMultiToolMod.MOD_ID)
public final class NanoMultiToolMod {
    public static final String MOD_ID = "nanomultitool";

    public NanoMultiToolMod(IEventBus modEventBus) {
        ModDataComponents.register(modEventBus);
        ModSounds.register(modEventBus);
        ModParticles.register(modEventBus);
        ModItems.register(modEventBus);
        ModEntities.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        modEventBus.addListener(ModNetworking::registerPayloads);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
