package com.starkarmory;

import com.mojang.logging.LogUtils;
import com.starkarmory.client.StarkClientEvents;
import com.starkarmory.config.StarkConfig;
import com.starkarmory.entity.IronManSentryEntity;
import com.starkarmory.logic.SuitEventHandler;
import com.starkarmory.network.ModNetworking;
import com.starkarmory.registry.ModBlockEntities;
import com.starkarmory.registry.ModBlocks;
import com.starkarmory.registry.ModCreativeTabs;
import com.starkarmory.registry.ModEntities;
import com.starkarmory.registry.ModItems;
import com.starkarmory.registry.ModParticles;
import com.starkarmory.registry.ModSounds;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(StarkArmoryMod.MOD_ID)
public final class StarkArmoryMod {
    public static final String MOD_ID = "starkarmory";
    public static final Logger LOGGER = LogUtils.getLogger();

    public StarkArmoryMod(FMLJavaModLoadingContext context) {
        var modBusGroup = context.getModBusGroup();

        ModBlocks.BLOCKS.register(modBusGroup);
        ModItems.ITEMS.register(modBusGroup);
        ModBlockEntities.BLOCK_ENTITIES.register(modBusGroup);
        ModEntities.ENTITIES.register(modBusGroup);
        ModParticles.PARTICLES.register(modBusGroup);
        ModSounds.SOUNDS.register(modBusGroup);
        ModCreativeTabs.CREATIVE_TABS.register(modBusGroup);

        FMLCommonSetupEvent.getBus(modBusGroup).addListener(this::onCommonSetup);
        EntityAttributeCreationEvent.BUS.addListener(this::onEntityAttributes);

        context.registerConfig(ModConfig.Type.COMMON, StarkConfig.COMMON_SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, StarkConfig.CLIENT_SPEC);

        SuitEventHandler.register();
        if (FMLEnvironment.dist.isClient()) {
            StarkClientEvents.register();
        }
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetworking::register);
        LOGGER.info("Stark Armory (Fisk-Themed Iron Man) initialized for Minecraft 26.3 Forge!");
    }

    private void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.IRON_MAN_SENTRY.get(), IronManSentryEntity.createAttributes().build());
    }
}
