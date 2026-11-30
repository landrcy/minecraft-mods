package com.airsteppers;

import com.airsteppers.network.ModNetworking;
import com.airsteppers.registry.ModArmorMaterials;
import com.airsteppers.registry.ModAttachments;
import com.airsteppers.registry.ModCreativeTabs;
import com.airsteppers.registry.ModEntities;
import com.airsteppers.registry.ModItems;
import com.airsteppers.registry.ModParticles;
import com.airsteppers.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(AirSteppersMod.MOD_ID)
public final class AirSteppersMod {
    public static final String MOD_ID = "airsteppers";

    public AirSteppersMod(IEventBus modEventBus) {
        ModArmorMaterials.register(modEventBus);
        ModSounds.register(modEventBus);
        ModParticles.register(modEventBus);
        ModItems.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModEntities.register(modEventBus);
        ModAttachments.register(modEventBus);
        modEventBus.addListener(ModNetworking::registerPayloads);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
