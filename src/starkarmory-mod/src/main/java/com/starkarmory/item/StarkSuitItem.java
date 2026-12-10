package com.starkarmory.item;

import com.starkarmory.suit.SuitType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Iron Man suit piece or Nanotech Arc Reactor Housing with Fisk's Superheroes-style stat tooltips.
 */
public class StarkSuitItem extends Item {
    private final SuitType suitType;
    private final boolean isNanotechHousing;

    public StarkSuitItem(SuitType suitType, boolean isNanotechHousing, Properties properties) {
        super(properties);
        this.suitType = suitType;
        this.isNanotechHousing = isNanotechHousing;
    }

    public SuitType getSuitType() {
        return suitType;
    }

    public boolean isNanotechHousing() {
        return isNanotechHousing;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        tooltipAdder.accept(Component.literal("Tier " + suitType.tier + " Suit  •  Stark Tech")
                .withStyle(ChatFormatting.GOLD));
        tooltipAdder.accept(Component.literal(String.format("  +%.1f%% Damage Reduction  |  +%.1f Punch",
                suitType.damageReduction * 100.0f, suitType.punchDamageBonus))
                .withStyle(ChatFormatting.AQUA));
        if (suitType == SuitType.MARK46) {
            tooltipAdder.accept(Component.literal("  Equip full 4-piece armor set to activate")
                    .withStyle(ChatFormatting.GRAY));
            tooltipAdder.accept(Component.literal("  [R] Repulsor Blast  [G] Hover  [V] Sentry Mode  [X] Faceplate")
                    .withStyle(ChatFormatting.DARK_AQUA));
        } else if (suitType == SuitType.MARK50) {
            tooltipAdder.accept(Component.literal("  Single-slot Chest Housing — press [V] for Nanite Suit-Up")
                    .withStyle(ChatFormatting.GRAY));
            tooltipAdder.accept(Component.literal("  [R] Crab Cannon  [C] Nano Blade  [Shift+C] Nano Shield  [G] Hover")
                    .withStyle(ChatFormatting.DARK_AQUA));
        } else if (suitType == SuitType.MARK85) {
            tooltipAdder.accept(Component.literal("  Single-slot Chest Housing — press [V] for Nanite Suit-Up")
                    .withStyle(ChatFormatting.GRAY));
            tooltipAdder.accept(Component.literal("  [R] Continuous Repulsor Beam  [C] Cycle Holo Shield / Blade  [G] Hover")
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        tooltipAdder.accept(Component.literal("  Double-Tap Space: Controlled Flight  |  Sprint: Supersonic Boost")
                .withStyle(ChatFormatting.YELLOW));
    }
}
