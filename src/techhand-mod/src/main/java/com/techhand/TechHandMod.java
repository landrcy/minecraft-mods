package com.techhand;

import com.mojang.logging.LogUtils;
import com.techhand.registry.ModArmorMaterials;
import com.techhand.registry.ModCreativeTabs;
import com.techhand.registry.ModItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

@Mod(TechHandMod.MOD_ID)
public class TechHandMod {
    public static final String MOD_ID = "techhand";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TechHandMod(IEventBus modEventBus, ModContainer modContainer) {
        ModArmorMaterials.register(modEventBus);
        ModItems.register(modEventBus);
        ModCreativeTabs.register(modEventBus);

        modEventBus.addListener(this::addCreative);
        LOGGER.info("Tech Hand mod initialized - Cybernetic Radioactive Core Rig ready!");
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT || event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModItems.TECH_HAND_RIG);
        }
    }
}
