package com.nanomultitool.logic;

import com.nanomultitool.item.MegaModuleItem;
import com.nanomultitool.item.NanoMultiToolItem;
import com.nanomultitool.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Dynamic Crafting Table recipe: combine Nano Multi-Tool + one or more MEGA Upgrade Modules
 * to unlock their Tier-2 MEGA forms while keeping durability, enchantments, and prior upgrades.
 */
public class NanoUpgradeRecipe extends CustomRecipe {
    public NanoUpgradeRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack tool = ItemStack.EMPTY;
        int newBits = 0;

        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof NanoMultiToolItem) {
                if (!tool.isEmpty()) return false;
                tool = s;
            } else if (s.getItem() instanceof MegaModuleItem mod) {
                newBits |= mod.getTargetForm().megaBit;
            } else {
                return false;
            }
        }
        if (tool.isEmpty() || newBits == 0) return false;
        int current = NanoMultiToolItem.getMegaMask(tool);
        return (current | newBits) != current;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack tool = ItemStack.EMPTY;
        int newBits = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.getItem() instanceof NanoMultiToolItem) {
                tool = s;
            } else if (s.getItem() instanceof MegaModuleItem mod) {
                newBits |= mod.getTargetForm().megaBit;
            }
        }
        ItemStack out = tool.copyWithCount(1);
        NanoMultiToolItem.setMegaMask(out, NanoMultiToolItem.getMegaMask(out) | newBits);
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.NANO_UPGRADE.get();
    }
}
