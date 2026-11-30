package com.nanomultitool.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nanomultitool.NanoMultiToolMod;
import com.nanomultitool.item.NanoMultiToolItem;
import com.nanomultitool.item.ToolForm;
import com.nanomultitool.network.ModNetworking;
import com.nanomultitool.registry.ModParticles;
import com.nanomultitool.registry.ModSounds;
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
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Heavy Two-Handed First-Person Weapon Stance (both hands visible gripping the long shaft)
 * + Aim-Aware Charge-Up Morphing Swing (0.35s wind-up smoothly shifting into Pickaxe/Shovel/Axe/Sword
 * right in front of you!) + Full-View Compound Bow / MEGA Railbow framing!
 */
@EventBusSubscriber(modid = NanoMultiToolMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class NanoFirstPersonHandler {
    private static boolean chargingSwing = false;
    private static int chargeTicks = 0;
    private static float swingFollowThrough = 0.0F;
    private static ToolForm clientTargetForm = ToolForm.PICKAXE;

    private NanoFirstPersonHandler() {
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
            chargingSwing = false;
            chargeTicks = 0;
            swingFollowThrough = 0.0F;
            return;
        }

        if (swingFollowThrough > 0.0F) {
            swingFollowThrough = Math.max(0.0F, swingFollowThrough - 0.14F);
        }

        boolean usingBow = player.isUsingItem() && player.getUseItem() == main;
        if (usingBow) {
            chargingSwing = false;
            chargeTicks = 0;
            clientTargetForm = ToolForm.BOW;
            return;
        }

        // Determine optimal form from what the player is looking at right now!
        ToolForm aimedForm = determineAimedForm(mc, main);
        boolean leftDown = mc.screen == null
                && GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (leftDown) {
            if (!chargingSwing) {
                chargingSwing = true;
                chargeTicks = 0;
                clientTargetForm = aimedForm;
                if (NanoMultiToolItem.getActiveForm(main) != aimedForm) {
                    ModNetworking.sendAction(ModNetworking.ACT_MORPH_TARGET, aimedForm.id, 0.0F);
                }
                player.playSound(ModSounds.CHARGE_HUM.get(), 0.42F, 1.0F);
            } else {
                chargeTicks++;
                if (aimedForm != clientTargetForm) {
                    clientTargetForm = aimedForm;
                    ModNetworking.sendAction(ModNetworking.ACT_MORPH_TARGET, aimedForm.id, 0.0F);
                }
                // Spawn subtle custom crimson nanobot shards swirling around the weapon while charging
                if (chargeTicks % 2 == 0) {
                    var look = player.getLookAngle();
                    mc.level.addParticle(ModParticles.NANO_SHARD.get(),
                            player.getX() + look.x * 0.85 + (player.getRandom().nextDouble() - 0.5) * 0.25,
                            player.getEyeY() - 0.28 + (player.getRandom().nextDouble() - 0.5) * 0.15,
                            player.getZ() + look.z * 0.85 + (player.getRandom().nextDouble() - 0.5) * 0.25,
                            0, 0.02, 0);
                }
            }
        } else if (chargingSwing) {
            // Release -> heavy plasma strike follow-through if charged >= 5 ticks (0.25s+)!
            float chargeFrac = Mth.clamp(chargeTicks / 7.0F, 0.0F, 1.0F);
            if (chargeTicks >= 5 && (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK)) {
                ModNetworking.sendAction(ModNetworking.ACT_CHARGED_STRIKE, clientTargetForm.id, chargeFrac);
            }
            swingFollowThrough = 1.0F;
            chargingSwing = false;
            chargeTicks = 0;
        } else {
            clientTargetForm = NanoMultiToolItem.getActiveForm(main);
        }
    }

    private static ToolForm determineAimedForm(Minecraft mc, ItemStack stack) {
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult) {
            return ToolForm.SWORD;
        }
        if (hit instanceof BlockHitResult bhr && mc.level != null) {
            return NanoMultiToolItem.determineBestFormForBlock(mc.level.getBlockState(bhr.getBlockPos()));
        }
        ToolForm current = NanoMultiToolItem.getActiveForm(stack);
        return current == ToolForm.BOW ? ToolForm.SWORD : current;
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) return;

        ItemStack main = player.getMainHandItem();
        if (!(main.getItem() instanceof NanoMultiToolItem)) return;

        // Cancel off-hand render when empty so our custom two-handed renderer controls BOTH arms cleanly!
        if (event.getHand() == InteractionHand.OFF_HAND) {
            if (event.getItemStack().isEmpty()) {
                event.setCanceled(true);
            }
            return;
        }

        // Cancel default 1-handed vanilla item render and render the TWO-HANDED heavy stance!
        event.setCanceled(true);

        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffer = event.getMultiBufferSource();
        int light = event.getPackedLight();
        float pt = event.getPartialTick();
        float t = player.tickCount + pt;

        boolean usingBow = player.isUsingItem() && player.getUseItem() == main;
        ToolForm form = usingBow ? ToolForm.BOW : (chargingSwing ? clientTargetForm : NanoMultiToolItem.getActiveForm(main));
        boolean mega = NanoMultiToolItem.isMega(main, form);
        float bowDraw = 0.0F;
        if (usingBow) {
            int used = main.getUseDuration(player) - player.getUseItemRemainingTicks();
            bowDraw = Mth.clamp((used + pt) / 16.0F, 0.0F, 1.0F);
        }

        float chargeEase = Mth.clamp((chargeTicks + (chargingSwing ? pt : 0.0F)) / 7.0F, 0.0F, 1.0F);
        float swing = Math.max(event.getSwingProgress(), swingFollowThrough);
        float swingArc = Mth.sin(swing * Mth.PI);
        float breathY = Mth.sin(t * 0.09F) * 0.012F;
        float breathX = Mth.cos(t * 0.06F) * 0.008F;

        PlayerRenderer playerRenderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(player);

        if (usingBow) {
            // ==================== FULL-VIEW COMPOUND BOW / MEGA RAILBOW STANCE ====================
            // Positioned cleanly in center-right view so 100% of both limbs, strings, and plasma arrow are visible!
            pose.pushPose();
            pose.translate(0.18F + breathX, -0.30F + breathY, -1.18F + bowDraw * 0.10F);
            pose.mulPose(Axis.YP.rotationDegrees(-74.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(-6.0F));
            float bowScale = mega ? 0.62F : 0.72F;
            pose.scale(bowScale, bowScale, bowScale);
            pose.translate(0.0F, -0.58F, 0.0F);
            NanoToolItemRenderer.renderLiveRig(pose, buffer, light, ToolForm.BOW, mega, bowDraw);
            pose.popPose();

            // Left hand bracing bow riser
            pose.pushPose();
            pose.translate(-0.18F, -0.46F + breathY, -0.88F);
            pose.mulPose(Axis.XP.rotationDegrees(72.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(-24.0F));
            pose.scale(0.75F, 0.75F, 0.75F);
            playerRenderer.renderLeftHand(pose, buffer, light, player);
            pose.popPose();

            // Right hand pulling back the glowing crimson bowstring!
            pose.pushPose();
            pose.translate(0.32F, -0.44F + breathY, -0.64F + bowDraw * 0.24F);
            pose.mulPose(Axis.XP.rotationDegrees(74.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(20.0F));
            pose.scale(0.75F, 0.75F, 0.75F);
            playerRenderer.renderRightHand(pose, buffer, light, player);
            pose.popPose();
        } else {
            // ==================== HEAVY TWO-HANDED WEAPON STANCE (LIKE REFERENCE!) ====================
            // Both hands gripping the long shaft across the bottom of the screen with real weight & charge wind-up!
            pose.pushPose();

            // Heavy wind-up pulls weapon back/up & tilts blade during 0.35s morph charge; release slams across!
            float windBackX = chargeEase * 0.22F - swingArc * 0.62F;
            float windBackY = chargeEase * 0.16F - swingArc * 0.14F;
            float windBackZ = chargeEase * 0.14F - swingArc * 0.24F;
            float windRotZ = -chargeEase * 24.0F + swingArc * 68.0F;
            float windRotY = -chargeEase * 18.0F + swingArc * 42.0F;

            // Global two-handed rig group (weapon + both gripping player arms move TOGETHER as one weighty unit!)
            pose.translate(0.02F + breathX + windBackX, -0.44F + breathY + windBackY, -0.96F + windBackZ);
            pose.mulPose(Axis.YP.rotationDegrees(windRotY));
            pose.mulPose(Axis.ZP.rotationDegrees(windRotZ));

            // 1. Render the EXACT 40-cube Nano Multi-Tool angled boldly across the lower screen!
            pose.pushPose();
            pose.translate(0.32F, -0.10F, -0.08F);
            pose.mulPose(Axis.ZP.rotationDegrees(62.0F));
            pose.mulPose(Axis.YP.rotationDegrees(14.0F));
            pose.mulPose(Axis.XP.rotationDegrees(-10.0F));
            float toolScale = mega ? 0.66F : 0.74F;
            pose.scale(toolScale, toolScale, toolScale);
            pose.translate(0.0F, -0.42F, 0.0F);
            NanoToolItemRenderer.renderLiveRig(pose, buffer, light, form, mega, 0.0F);
            pose.popPose();

            // 2. Left hand gripping the lower pommel/grip section (lower-left!)
            pose.pushPose();
            pose.translate(-0.42F, -0.18F, 0.20F);
            pose.mulPose(Axis.XP.rotationDegrees(66.0F));
            pose.mulPose(Axis.YP.rotationDegrees(18.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(-36.0F));
            pose.scale(0.88F, 0.88F, 0.88F);
            playerRenderer.renderLeftHand(pose, buffer, light, player);
            pose.popPose();

            // 3. Right hand gripping the upper shaft right below the crimson core hub (center-right!)
            pose.pushPose();
            pose.translate(0.14F, -0.06F, 0.14F);
            pose.mulPose(Axis.XP.rotationDegrees(62.0F));
            pose.mulPose(Axis.YP.rotationDegrees(-12.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(32.0F));
            pose.scale(0.88F, 0.88F, 0.88F);
            playerRenderer.renderRightHand(pose, buffer, light, player);
            pose.popPose();

            pose.popPose();
        }
    }
}
