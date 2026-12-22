package dev.nullaperture;

import dev.nullaperture.network.ModNetwork;
import dev.nullaperture.strike.NullApertureCommands;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod(NullApertureMod.MOD_ID)
public class NullApertureMod {
    public static final String MOD_ID = "nullaperture";

    public NullApertureMod(IEventBus modEventBus, ModContainer modContainer) {
        ModRegistries.register(modEventBus);
        modEventBus.addListener(ModNetwork::registerPayloads);
        modEventBus.addListener(this::addCreative);

        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES
                || event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ModRegistries.P07_DESIGNATOR.get());
        }
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(ModRegistries.NULL_MONOLITH_ITEM.get());
        }
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        NullApertureCommands.register(event.getDispatcher());
    }
}
