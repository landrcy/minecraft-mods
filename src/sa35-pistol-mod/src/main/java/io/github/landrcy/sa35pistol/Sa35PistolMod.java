package io.github.landrcy.sa35pistol;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/**
 * Main entrypoint for the Springfield Armory SA-35 (Browning Hi-Power 9mm) Fabric 26.3 mod.
 */
public final class Sa35PistolMod implements ModInitializer {

    public static final String MOD_ID = "sa35pistol";

    public static final Identifier SA35_PISTOL_ID = Identifier.fromNamespaceAndPath(MOD_ID, "sa35_pistol");
    public static final ResourceKey<Item> SA35_PISTOL_KEY = ResourceKey.create(Registries.ITEM, SA35_PISTOL_ID);

    public static Item SA35_PISTOL;

    @Override
    public void onInitialize() {
        SA35_PISTOL = Registry.register(
                BuiltInRegistries.ITEM,
                SA35_PISTOL_KEY,
                new Sa35PistolItem(new Item.Properties()
                        .setId(SA35_PISTOL_KEY)
                        .stacksTo(1))
        );

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(entries ->
                entries.accept(SA35_PISTOL)
        );
    }
}
