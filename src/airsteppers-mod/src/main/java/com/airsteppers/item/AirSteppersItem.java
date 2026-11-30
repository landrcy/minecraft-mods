package com.airsteppers.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class AirSteppersItem extends ArmorItem {
    public AirSteppersItem(Holder<ArmorMaterial> material, Properties properties) {
        super(material, Type.BOOTS, properties);
    }

    public static boolean isWearing(LivingEntity entity) {
        return entity != null && entity.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof AirSteppersItem;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.airsteppers.boots.1").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.airsteppers.boots.2").withStyle(ChatFormatting.WHITE));
        tooltip.add(Component.translatable("tooltip.airsteppers.boots.3").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.airsteppers.boots.4").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.airsteppers.boots.5").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
