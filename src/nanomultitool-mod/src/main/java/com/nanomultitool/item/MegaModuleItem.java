package com.nanomultitool.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class MegaModuleItem extends Item {
    private final ToolForm targetForm;

    public MegaModuleItem(ToolForm targetForm, Properties properties) {
        super(properties);
        this.targetForm = targetForm;
    }

    public ToolForm getTargetForm() {
        return this.targetForm;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.literal("Unlocks Tier-2 MEGA " + targetForm.label).withStyle(ChatFormatting.RED));
        tooltip.add(Component.translatable("tooltip.nanomultitool.module_hint").withStyle(ChatFormatting.GRAY));
    }
}
