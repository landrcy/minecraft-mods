package com.nanomultitool.item;

import com.nanomultitool.entity.NanoBoltEntity;
import com.nanomultitool.registry.ModDataComponents;
import com.nanomultitool.registry.ModParticles;
import com.nanomultitool.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Two-handed monolithic obsidian-black & glowing crimson nanotech multi-tool.
 * Uses custom synthesized sounds, custom registered particles, and exact 40-cube Blockbench morphing.
 */
public class NanoMultiToolItem extends Item {
    public NanoMultiToolItem(Properties properties) {
        super(properties.attributes(createBaseAttributes()));
    }

    private static ItemAttributeModifiers createBaseAttributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 9.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(BASE_ATTACK_SPEED_ID, -2.3, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    public static ToolForm getActiveForm(ItemStack stack) {
        int id = stack.getOrDefault(ModDataComponents.ACTIVE_FORM.get(), ToolForm.PICKAXE.id);
        return ToolForm.byId(id);
    }

    public static void setActiveForm(ItemStack stack, ToolForm form) {
        stack.set(ModDataComponents.ACTIVE_FORM.get(), form.id);
    }

    public static int getMegaMask(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.MEGA_MASK.get(), 0);
    }

    public static void setMegaMask(ItemStack stack, int mask) {
        stack.set(ModDataComponents.MEGA_MASK.get(), mask);
    }

    public static boolean isMega(ItemStack stack, ToolForm form) {
        return form.isMegaUnlocked(getMegaMask(stack));
    }

    public static ToolForm determineBestFormForBlock(BlockState state) {
        if (state.is(BlockTags.MINEABLE_WITH_AXE) || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) {
            return ToolForm.AXE;
        }
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL) || state.is(BlockTags.SAND) || state.is(BlockTags.DIRT)) {
            return ToolForm.SHOVEL;
        }
        return ToolForm.PICKAXE;
    }

    public static void morphWithFeedback(Level level, Player player, ItemStack stack, ToolForm target) {
        ToolForm current = getActiveForm(stack);
        if (current == target) {
            return;
        }
        setActiveForm(stack, target);
        if (level instanceof ServerLevel sl) {
            boolean mega = isMega(stack, target);
            sl.playSound(null, player.blockPosition(), ModSounds.MORPH_SHIFT.get(),
                    SoundSource.PLAYERS, 0.72F, mega ? 0.88F : 1.08F);
            sl.sendParticles(ModParticles.NANO_SHARD.get(),
                    player.getX() + player.getLookAngle().x * 0.8,
                    player.getEyeY() - 0.28,
                    player.getZ() + player.getLookAngle().z * 0.8,
                    mega ? 14 : 8, 0.25, 0.22, 0.25, 0.06);
        }
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        ToolForm best = determineBestFormForBlock(state);
        boolean mega = isMega(stack, best);
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                || state.is(BlockTags.MINEABLE_WITH_SHOVEL)
                || state.is(BlockTags.MINEABLE_WITH_AXE)
                || state.is(BlockTags.LEAVES)) {
            return mega ? 22.0F : 13.5F;
        }
        return mega ? 8.5F : 5.5F;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return true;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // Quick field upgrade: Shift + Right-Click while holding a MEGA Module in the other hand
        if (player.isShiftKeyDown()) {
            InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack otherStack = player.getItemInHand(otherHand);
            if (otherStack.getItem() instanceof MegaModuleItem module) {
                ToolForm target = module.getTargetForm();
                int mask = getMegaMask(stack);
                if (!target.isMegaUnlocked(mask)) {
                    if (!level.isClientSide) {
                        setMegaMask(stack, mask | target.megaBit);
                        setActiveForm(stack, target);
                        if (!player.getAbilities().instabuild) {
                            otherStack.shrink(1);
                        }
                        level.playSound(null, player.blockPosition(), ModSounds.MORPH_SHIFT.get(),
                                SoundSource.PLAYERS, 1.0F, 0.72F);
                        if (level instanceof ServerLevel sl) {
                            sl.sendParticles(ModParticles.PLASMA_RING.get(), player.getX(), player.getEyeY() - 0.3, player.getZ(),
                                    1, 0, 0, 0, 0);
                            sl.sendParticles(ModParticles.NANO_SHARD.get(), player.getX(), player.getEyeY() - 0.3, player.getZ(),
                                    24, 0.5, 0.4, 0.5, 0.12);
                        }
                    }
                    return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
                }
            }
        }

        // Hold Right-Click -> morph into Compound Bow / MEGA Railbow with custom laser tension sound
        if (!level.isClientSide) {
            morphWithFeedback(level, player, stack, ToolForm.BOW);
            level.playSound(null, player.blockPosition(), ModSounds.BOW_DRAW.get(),
                    SoundSource.PLAYERS, 0.65F, isMega(stack, ToolForm.BOW) ? 0.82F : 1.05F);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player)) {
            return;
        }
        int used = this.getUseDuration(stack, entity) - timeLeft;
        float power = Math.min(1.0F, used / 16.0F);
        if (power < 0.18F) {
            return;
        }
        if (!level.isClientSide) {
            boolean megaBow = isMega(stack, ToolForm.BOW);
            NanoBoltEntity bolt = new NanoBoltEntity(level, player, power, megaBow);
            level.addFreshEntity(bolt);
            stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            level.playSound(null, player.blockPosition(),
                    megaBow ? ModSounds.MEGA_BOW_FIRE.get() : ModSounds.BOW_FIRE.get(),
                    SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stack.isDamaged();
    }

    @Override
    public Component getName(ItemStack stack) {
        ToolForm active = getActiveForm(stack);
        boolean mega = isMega(stack, active);
        if (mega) {
            return Component.literal("MEGA Nano Multi-Tool [" + active.label + "]").withStyle(ChatFormatting.RED);
        }
        return Component.literal("Nano Multi-Tool [" + active.label + "]").withStyle(ChatFormatting.WHITE);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.nanomultitool.desc").withStyle(ChatFormatting.GRAY));
        int mask = getMegaMask(stack);
        if (mask == 0) {
            tooltip.add(Component.translatable("tooltip.nanomultitool.upgrade_hint").withStyle(ChatFormatting.DARK_RED));
        } else {
            StringBuilder sb = new StringBuilder("MEGA Forms: ");
            boolean first = true;
            for (ToolForm f : ToolForm.values()) {
                if (f.isMegaUnlocked(mask)) {
                    if (!first) sb.append(", ");
                    sb.append(f.label);
                    first = false;
                }
            }
            tooltip.add(Component.literal(sb.toString()).withStyle(ChatFormatting.RED));
        }
    }
}
