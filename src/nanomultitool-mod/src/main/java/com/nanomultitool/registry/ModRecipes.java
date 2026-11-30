package com.nanomultitool.registry;

import com.nanomultitool.NanoMultiToolMod;
import com.nanomultitool.logic.NanoUpgradeRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, NanoMultiToolMod.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<NanoUpgradeRecipe>> NANO_UPGRADE =
            RECIPE_SERIALIZERS.register("nano_upgrade", () -> new SimpleCraftingRecipeSerializer<>(NanoUpgradeRecipe::new));

    private ModRecipes() {
    }

    public static void register(IEventBus eventBus) {
        RECIPE_SERIALIZERS.register(eventBus);
    }
}
