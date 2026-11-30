package com.techhand.item;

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

/**
 * Equippable Cybernetic Tech Hand Rig (Chestplate slot).
 * While worn, both Minecraft-style robotic hands appear in front of the player,
 * with a glass chamber and rotating radioactive core in the left hand powering the rig.
 */
public class TechHandRigItem extends ArmorItem {
    public TechHandRigItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    public static boolean isWearingRig(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        return entity.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof TechHandRigItem;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.techhand.tech_hand_rig.line1")
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.techhand.tech_hand_rig.line2")
                .withStyle(ChatFormatting.GREEN));
        tooltipComponents.add(Component.translatable("tooltip.techhand.tech_hand_rig.line3", "H")
                .withStyle(ChatFormatting.DARK_AQUA));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
