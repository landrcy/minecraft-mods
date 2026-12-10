package com.starkarmory.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starkarmory.StarkArmoryMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;

/**
 * Ergonomic left-hand default keybinds for all Fisk-style Iron Man abilities (all rebindable in Controls).
 */
public final class StarkKeyMappings {
    public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "starkarmory"));

    public static final KeyMapping KEY_PRIMARY = new KeyMapping(
            "key." + StarkArmoryMod.MOD_ID + ".ability_primary", InputConstants.KEY_R, CATEGORY);
    public static final KeyMapping KEY_SECONDARY = new KeyMapping(
            "key." + StarkArmoryMod.MOD_ID + ".ability_secondary", InputConstants.KEY_C, CATEGORY);
    public static final KeyMapping KEY_HOVER = new KeyMapping(
            "key." + StarkArmoryMod.MOD_ID + ".ability_hover", InputConstants.KEY_G, CATEGORY);
    public static final KeyMapping KEY_TRANSFORM = new KeyMapping(
            "key." + StarkArmoryMod.MOD_ID + ".ability_transform", InputConstants.KEY_V, CATEGORY);
    public static final KeyMapping KEY_MASK = new KeyMapping(
            "key." + StarkArmoryMod.MOD_ID + ".mask_toggle", InputConstants.KEY_X, CATEGORY);

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(KEY_PRIMARY);
        event.register(KEY_SECONDARY);
        event.register(KEY_HOVER);
        event.register(KEY_TRANSFORM);
        event.register(KEY_MASK);
    }

    public static String shortKeyLabel(KeyMapping key) {
        String s = key.getTranslatedKeyMessage().getString();
        return s.length() > 6 ? s.substring(0, 6).toUpperCase() : s.toUpperCase();
    }

    private StarkKeyMappings() {}
}
