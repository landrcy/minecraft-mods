package dev.nullaperture.item;

import dev.nullaperture.ModRegistries;
import dev.nullaperture.entity.NullApertureStrikeEntity;
import dev.nullaperture.network.ModNetwork;
import dev.nullaperture.strike.StrikeSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * P-07 Orbital Designator — clinical aerospace targeting remote for the P-07 "Null Aperture" strike.
 * Hold right-click for 1.0s (20 ticks) to acquire vector & trigger Phase Collapse.
 * Shift + right-click toggles TERRAIN DAMAGE (ARMED / SIM).
 */
public class P07DesignatorItem extends Item {
    public static final int CHARGE_TICKS = 20;
    public static final double MAX_RANGE = 280.0;

    public P07DesignatorItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    public static BlockHitResult raycastTarget(Player player) {
        Vec3 eye = player.getEyePosition(1.0f);
        Vec3 look = player.getViewVector(1.0f);
        Vec3 end = eye.add(look.scale(MAX_RANGE));
        return player.level().clip(new ClipContext(
                eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.isShiftKeyDown()) {
            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                StrikeSettings.terrainDamage = !StrikeSettings.terrainDamage;
                ModNetwork.broadcastCue(serverLevel, ModNetwork.CUE_SETTINGS_SYNC, -1,
                        player.getX(), player.getY(), player.getZ());
                level.playSound(null, player.blockPosition(), ModRegistries.SOUND_LOCK_TICK.get(),
                        SoundSource.PLAYERS, 0.7f, StrikeSettings.terrainDamage ? 1.15f : 0.75f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingUseDuration) {
        if (!(living instanceof Player player)) return;
        int elapsed = getUseDuration(stack, living) - remainingUseDuration;

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            if (elapsed > 0 && elapsed < CHARGE_TICKS && elapsed % 4 == 0) {
                float pitch = 0.85f + 0.45f * (elapsed / (float) CHARGE_TICKS);
                level.playSound(null, player.blockPosition(), ModRegistries.SOUND_LOCK_TICK.get(),
                        SoundSource.PLAYERS, 0.55f, pitch);
            }
            if (elapsed == CHARGE_TICKS) {
                BlockHitResult hit = raycastTarget(player);
                if (hit.getType() == HitResult.Type.BLOCK) {
                    Vec3 target = Vec3.atBottomCenterOf(hit.getBlockPos());
                    NullApertureStrikeEntity strike = new NullApertureStrikeEntity(serverLevel, target,
                            StrikeSettings.terrainDamage, StrikeSettings.knockback, StrikeSettings.cinemaMode);
                    serverLevel.addFreshEntity(strike);
                    level.playSound(null, player.blockPosition(), ModRegistries.SOUND_LOCK_CONFIRM.get(),
                            SoundSource.PLAYERS, 0.9f, 1.0f);
                } else {
                    level.playSound(null, player.blockPosition(), ModRegistries.SOUND_LOCK_TICK.get(),
                            SoundSource.PLAYERS, 0.6f, 0.45f);
                }
                player.stopUsingItem();
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("DESIGNATION // P-07 \"NULL APERTURE\"").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("HOLD RMB: ACQUIRE VECTOR (280m)").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("SHIFT+RMB: TOGGLE TERRAIN DAMAGE").withStyle(ChatFormatting.DARK_GRAY));
    }
}
