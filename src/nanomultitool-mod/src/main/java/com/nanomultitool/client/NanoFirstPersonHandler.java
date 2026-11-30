package com.nanomultitool.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nanomultitool.NanoMultiToolMod;
import com.nanomultitool.item.NanoMultiToolItem;
import com.nanomultitool.item.ToolForm;
import com.nanomultitool.network.ModNetworking;
import com.nanomultitool.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Nano Multi-Tool v2.2 First-Person Controller:
 * - Natural heroic upright two-handed grip (properly oriented -X arms gripping the lower shaft — ZERO blocking!)
 * - Forward-facing Compound Bow / MEGA Railbow (+84 deg YP: curved riser & plasma arrow aim straight ahead!)
 * - Pause-In-Place Visible Transformation (~0.55s hold whenever you hit a new block/mob type so you can visibly
 *   watch all 40 titanium-crimson panels fold, slide, and lock into place!)
 * - Always KEEPS the last form you were using (never resets when swinging air or finishing a bow shot!)
 * - Clean, readable overhead-to-diagonal swing arc + ambient floating crimson nano-sparks!
 */
@EventBusSubscriber(modid = NanoMultiToolMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class NanoFirstPersonHandler {
    private static final int MORPH_PAUSE_DURATION = 11; // ~0.55s steady pause to visibly watch transformation!

    private static int morphPauseTicks = 0;
    private static ToolForm pendingMorphForm = null;
    private static ToolForm lastObservedForm = null;
    private static float cleanSwingAnim = 0.0F;

    private NanoFirstPersonHandler() {
    }

    /**
     * When the player clicks/hits a block or mob that needs a DIFFERENT tool form than the currently active one,
     * pause the swing cleanly for ~0.55s, hold the weapon steady in front of the player, and trigger the visible
     * mechanical morph transformation + metallic clank sound!
     */
    @SubscribeEvent
    public static void onInteractionTriggered(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.screen != null) {
            return;
        }
        ItemStack main = player.getMainHandItem();
        if (!(main.getItem() instanceof NanoMultiToolItem)) {
            return;
        }

        // If we are currently mid-transformation pause, hold steady so the player can watch it finish locking in!
        if (morphPauseTicks > 0) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }

        ToolForm current = NanoMultiToolItem.getActiveForm(main);
        ToolForm aimed = determineRequiredFormFromTarget(mc, current);

        if (aimed != current) {
            // New target type! Pause in place for 0.55s & visibly transform into the new form!
            morphPauseTicks = MORPH_PAUSE_DURATION;
            pendingMorphForm = aimed;
            ModNetworking.sendAction(ModNetworking.ACT_MORPH_TARGET, aimed.id, 0.0F);
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }

        // Already in the right form -> trigger crisp, readable weapon swing!
        cleanSwingAnim = 1.0F;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused() || mc.level == null) {
            return;
        }
        ItemStack main = player.getMainHandItem();
        if (!(main.getItem() instanceof NanoMultiToolItem)) {
            morphPauseTicks = 0;
            pendingMorphForm = null;
            lastObservedForm = null;
            cleanSwingAnim = 0.0F;
            return;
        }

        ToolForm active = NanoMultiToolItem.getActiveForm(main);
        if (lastObservedForm != null && active != lastObservedForm && morphPauseTicks == 0
                && !(player.isUsingItem() && player.getUseItem() == main)) {
            // Catch server-driven morphs (e.g., Shift+RMB MEGA module install) with the clean showcase pause too!
            morphPauseTicks = 8;
            pendingMorphForm = active;
        }
        lastObservedForm = active;

        if (morphPauseTicks > 0) {
            morphPauseTicks--;
            // Emit glowing crimson nanobot sparks while panels mechanically rearrange!
            var look = player.getLookAngle();
            for (int k = 0; k < 2; k++) {
                mc.level.addParticle(ModParticles.NANO_SHARD.get(),
                        player.getX() + look.x * 0.85 + (player.getRandom().nextDouble() - 0.5) * 0.28,
                        player.getEyeY() - 0.24 + (player.getRandom().nextDouble() - 0.5) * 0.24,
                        player.getZ() + look.z * 0.85 + (player.getRandom().nextDouble() - 0.5) * 0.28,
                        (player.getRandom().nextDouble() - 0.5) * 0.03,
                        0.02 + player.getRandom().nextDouble() * 0.02,
                        (player.getRandom().nextDouble() - 0.5) * 0.03);
            }
            if (morphPauseTicks == 0) {
                pendingMorphForm = null;
            }
        } else {
            // Gentle ambient crimson nano-spark glow drifting off the held weapon!
            boolean mega = NanoMultiToolItem.isMega(main, active);
            if (player.tickCount % (mega ? 5 : 9) == 0) {
                var look = player.getLookAngle();
                mc.level.addParticle(ModParticles.NANO_SHARD.get(),
                        player.getX() + look.x * 0.90 + (player.getRandom().nextDouble() - 0.5) * 0.22,
                        player.getEyeY() - 0.26 + (player.getRandom().nextDouble() - 0.5) * 0.18,
                        player.getZ() + look.z * 0.90 + (player.getRandom().nextDouble() - 0.5) * 0.22,
                        0.0, 0.015, 0.0);
            }
        }

        if (cleanSwingAnim > 0.0F) {
            cleanSwingAnim = Math.max(0.0F, cleanSwingAnim - 0.15F);
        }
    }

    /**
     * Returns the optimal tool form ONLY when actively looking at a mob or block;
     * when swinging in empty air, ALWAYS keeps the last form you were using!
     */
    private static ToolForm determineRequiredFormFromTarget(Minecraft mc, ToolForm currentForm) {
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult) {
            return ToolForm.SWORD;
        }
        if (hit instanceof BlockHitResult bhr && mc.level != null) {
            return NanoMultiToolItem.determineBestFormForBlock(mc.level.getBlockState(bhr.getBlockPos()));
        }
        return currentForm;
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) return;

        ItemStack main = player.getMainHandItem();
        if (!(main.getItem() instanceof NanoMultiToolItem)) return;

        if (event.getHand() == InteractionHand.OFF_HAND) {
            if (event.getItemStack().isEmpty()) {
                event.setCanceled(true);
            }
            return;
        }

        event.setCanceled(true);

        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffer = event.getMultiBufferSource();
        int light = event.getPackedLight();
        float pt = event.getPartialTick();
        float t = player.tickCount + pt;

        boolean usingBow = player.isUsingItem() && player.getUseItem() == main;
        ToolForm activeForm = NanoMultiToolItem.getActiveForm(main);
        ToolForm renderForm = usingBow ? ToolForm.BOW : (pendingMorphForm != null ? pendingMorphForm : activeForm);
        boolean mega = NanoMultiToolItem.isMega(main, renderForm);

        float bowDraw = 0.0F;
        if (usingBow) {
            int used = main.getUseDuration(player) - player.getUseItemRemainingTicks();
            bowDraw = Mth.clamp((used + pt) / 16.0F, 0.0F, 1.0F);
        }

        // Smooth morph pause blend (0 -> 1 -> 0): holds weapon steady right in front of you during transformation!
        float morphBlend = 0.0F;
        if (morphPauseTicks > 0) {
            float prog = 1.0F - ((morphPauseTicks - pt) / (float) MORPH_PAUSE_DURATION);
            morphBlend = Mth.sin(Mth.clamp(prog, 0.0F, 1.0F) * Mth.PI);
        }

        // Slower, super-readable mechanical morph speed during pause so you see every plate unfold & lock!
        float morphSpeed = morphPauseTicks > 0 ? 5.6F : 10.5F;

        float breathY = Mth.sin(t * 0.09F) * 0.010F;
        float breathX = Mth.cos(t * 0.06F) * 0.006F;

        PlayerRenderer playerRenderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(player);

        if (usingBow || renderForm == ToolForm.BOW) {
            // ==================== FORWARD-FACING COMPOUND BOW / MEGA RAILBOW STANCE ====================
            // +X in NanoMegaRigData is FORWARD (bow riser & arrowhead); +84 deg YP aims +X straight forward (-Z)!
            float aimPull = usingBow ? 1.0F : 0.0F;
            pose.pushPose();
            pose.translate(
                    Mth.lerp(aimPull, 0.28F, 0.16F) + breathX - morphBlend * 0.10F,
                    Mth.lerp(aimPull, -0.34F, -0.22F) + breathY + morphBlend * 0.08F,
                    Mth.lerp(aimPull, -1.08F, -1.16F) + bowDraw * 0.08F
            );
            pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(morphBlend, 84.0F, 64.0F)));
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(aimPull, -8.0F, -2.0F)));
            pose.mulPose(Axis.XP.rotationDegrees(-4.0F));
            float bowScale = mega ? 0.62F : 0.72F;
            pose.scale(bowScale, bowScale, bowScale);
            pose.translate(0.0F, -0.56F, 0.0F);
            NanoToolItemRenderer.renderLiveRig(pose, buffer, light, ToolForm.BOW, mega, bowDraw, morphBlend, morphSpeed);
            pose.popPose();

            // Left hand reaching cleanly forward from bottom-left to brace the bow riser (properly oriented -X pitch!)
            pose.pushPose();
            pose.translate(-0.20F, -0.58F + breathY, -0.28F);
            pose.mulPose(Axis.YP.rotationDegrees(-24.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(14.0F));
            pose.mulPose(Axis.XP.rotationDegrees(-76.0F));
            pose.scale(0.68F, 0.68F, 0.68F);
            renderCenteredArm(playerRenderer, player, pose, buffer, light, false);
            pose.popPose();

            // Right hand reaching from bottom-right to grip/pull back the glowing crimson bowstring!
            pose.pushPose();
            pose.translate(0.46F, -0.52F + breathY, -0.18F + bowDraw * 0.22F);
            pose.mulPose(Axis.YP.rotationDegrees(18.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(-14.0F));
            pose.mulPose(Axis.XP.rotationDegrees(-80.0F));
            pose.scale(0.68F, 0.68F, 0.68F);
            renderCenteredArm(playerRenderer, player, pose, buffer, light, true);
            pose.popPose();
        } else {
            // ==================== HEROIC UPRIGHT TWO-HANDED WEAPON STANCE ====================
            // Smooth, readable overhead-to-forward chop swing (held steady during morphPauseTicks!)
            float rawSwing = morphPauseTicks > 0 ? 0.0F : Math.max(event.getSwingProgress(), cleanSwingAnim);
            float swingArc = Mth.sin(rawSwing * Mth.PI);
            float swingFwd = swingArc * 0.20F;
            float swingDrop = -swingArc * 0.14F;
            float swingSweepX = -swingArc * 0.14F;
            // After YP(+74), local -Z pitches the weapon head STRAIGHT FORWARD into the target!
            float swingChopZ = -swingArc * 56.0F;
            float swingRollX = swingArc * 10.0F;

            // 1. Render the EXACT 40-cube Nano Multi-Tool upright & facing FORWARD in crisp heroic 3/4 view!
            pose.pushPose();
            pose.translate(
                    Mth.lerp(morphBlend, 0.28F, 0.08F) + breathX + swingSweepX,
                    Mth.lerp(morphBlend, -0.30F, -0.18F) + breathY + swingDrop,
                    Mth.lerp(morphBlend, -0.94F, -0.90F) - swingFwd
            );
            // YP(+74) aims Pickaxe/Axe/Sword/Shovel forward; during morph pause turns to +36 so full silhouette is showcased!
            pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(morphBlend, 74.0F, 36.0F)));
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(morphBlend, -12.0F, -4.0F) + swingChopZ));
            pose.mulPose(Axis.XP.rotationDegrees(-6.0F + swingRollX));
            float toolScale = mega ? 0.62F : 0.70F;
            pose.scale(toolScale, toolScale, toolScale);
            pose.translate(0.0F, -0.46F, 0.0F);
            NanoToolItemRenderer.renderLiveRig(pose, buffer, light, renderForm, mega, 0.0F, morphBlend, morphSpeed);
            pose.popPose();

            // 2. Left hand coming cleanly from bottom-left to grip the lower pommel (ZERO weapon obstruction!)
            pose.pushPose();
            pose.translate(-0.08F + swingSweepX * 0.45F, -0.70F + breathY + swingDrop * 0.5F, -0.44F - swingFwd * 0.45F);
            pose.mulPose(Axis.YP.rotationDegrees(-36.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(16.0F));
            pose.mulPose(Axis.XP.rotationDegrees(-74.0F + swingChopZ * 0.35F));
            pose.scale(0.64F, 0.64F, 0.64F);
            renderCenteredArm(playerRenderer, player, pose, buffer, light, false);
            pose.popPose();

            // 3. Right hand coming cleanly from bottom-right to grip the upper shaft right below the crimson core!
            pose.pushPose();
            pose.translate(0.50F + swingSweepX * 0.60F, -0.56F + breathY + swingDrop * 0.65F, -0.42F - swingFwd * 0.60F);
            pose.mulPose(Axis.YP.rotationDegrees(24.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(-12.0F));
            pose.mulPose(Axis.XP.rotationDegrees(-78.0F + swingChopZ * 0.45F));
            pose.scale(0.64F, 0.64F, 0.64F);
            renderCenteredArm(playerRenderer, player, pose, buffer, light, true);
            pose.popPose();
        }
    }

    /**
     * Renders a properly centered player arm (shoulder at Y=0, fist at Y=+12/16) so negative-X pitch
     * naturally tucks the shoulder off-screen and extends only the forearm & gripping hand forward onto the handle!
     */
    private static void renderCenteredArm(
            PlayerRenderer playerRenderer,
            LocalPlayer player,
            PoseStack pose,
            MultiBufferSource buffer,
            int light,
            boolean isRight
    ) {
        pose.pushPose();
        pose.translate(isRight ? (6.0F / 16.0F) : (-6.0F / 16.0F), 0.0F, 0.0F);
        if (isRight) {
            playerRenderer.renderRightHand(pose, buffer, light, player);
        } else {
            playerRenderer.renderLeftHand(pose, buffer, light, player);
        }
        pose.popPose();
    }
}
