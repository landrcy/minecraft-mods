package com.starkarmory.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.starkarmory.StarkArmoryMod;
import com.starkarmory.client.model.IronManSuitModel;
import com.starkarmory.client.particle.StarkParticlesClient;
import com.starkarmory.client.render.IronManPlayerLayer;
import com.starkarmory.client.render.IronManSentryRenderer;
import com.starkarmory.client.render.RepulsorBoltRenderer;
import com.starkarmory.client.render.SuitDisplayStandRenderer;
import com.starkarmory.registry.ModBlockEntities;
import com.starkarmory.registry.ModEntities;
import com.starkarmory.suit.SuitState;
import com.starkarmory.suit.SuitStateManager;
import com.starkarmory.suit.SuitType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.client.event.RenderAvatarEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;

import java.util.EnumMap;
import java.util.Map;

/**
 * Registers all client-side models, renderers, player armor layer, 1st-person gauntlet arm rendering,
 * 3rd-person supersonic flight body tilt & barrel rolls, FOV surge, JARVIS HUD, and custom particles.
 */
public final class StarkClientEvents {
    private static final Map<SuitType, IronManSuitModel> FIRST_PERSON_MODELS = new EnumMap<>(SuitType.class);
    private static boolean pushedFlightTransform = false;

    private StarkClientEvents() {}

    public static void register() {
        RegisterKeyMappingsEvent.BUS.addListener(StarkKeyMappings::register);
        RegisterParticleProvidersEvent.BUS.addListener(StarkParticlesClient::registerProviders);
        EntityRenderersEvent.RegisterLayerDefinitions.BUS.addListener(StarkClientEvents::onRegisterLayerDefs);
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(StarkClientEvents::onRegisterRenderers);
        EntityRenderersEvent.AddLayers.BUS.addListener(StarkClientEvents::onAddLayers);
        AddGuiOverlayLayersEvent.BUS.addListener(StarkClientEvents::onAddGuiLayers);
        RenderArmEvent.BUS.addListener(StarkClientEvents::onRenderArm);
        RenderAvatarEvent.Pre.BUS.addListener(StarkClientEvents::onRenderAvatarPre);
        RenderAvatarEvent.Post.BUS.addListener(StarkClientEvents::onRenderAvatarPost);
        ComputeFovModifierEvent.BUS.addListener(StarkClientEvents::onComputeFov);
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(e -> SuitStateManager.clearClient());
        StarkInputController.register();
    }

    private static void onRegisterLayerDefs(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(IronManSuitModel.MARK46_LAYER, IronManSuitModel::createMark46Layer);
        event.registerLayerDefinition(IronManSuitModel.MARK50_LAYER, IronManSuitModel::createMark50Layer);
        event.registerLayerDefinition(IronManSuitModel.MARK85_LAYER, IronManSuitModel::createMark85Layer);
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.IRON_MAN_SENTRY.get(), IronManSentryRenderer::new);
        event.registerEntityRenderer(ModEntities.REPULSOR_BOLT.get(), RepulsorBoltRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SUIT_DISPLAY_STAND.get(), SuitDisplayStandRenderer::new);
    }

    private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        FIRST_PERSON_MODELS.clear();
        FIRST_PERSON_MODELS.put(SuitType.MARK46, new IronManSuitModel(SuitType.MARK46, event.getEntityModels().bakeLayer(IronManSuitModel.MARK46_LAYER)));
        FIRST_PERSON_MODELS.put(SuitType.MARK50, new IronManSuitModel(SuitType.MARK50, event.getEntityModels().bakeLayer(IronManSuitModel.MARK50_LAYER)));
        FIRST_PERSON_MODELS.put(SuitType.MARK85, new IronManSuitModel(SuitType.MARK85, event.getEntityModels().bakeLayer(IronManSuitModel.MARK85_LAYER)));

        for (PlayerModelType modelType : event.getModelTypes()) {
            AvatarRenderer<AbstractClientPlayer> renderer = event.getPlayerRenderer(modelType);
            if (renderer != null) {
                renderer.addLayer(new IronManPlayerLayer(renderer, event.getEntityModels()));
            }
        }
    }

    private static void onAddGuiLayers(AddGuiOverlayLayersEvent event) {
        event.getLayeredDraw().addAbove(
                ForgeLayeredDraw.PRE_SLEEP_STACK,
                Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "iron_man_hud"),
                ForgeLayeredDraw.CAMERA_OVERLAY,
                IronManHudOverlay::extract
        );
    }

    /**
     * Replaces vanilla bare arm in 1st-person with our sculpted 3D Iron Man forearm gauntlet,
     * emissive palm repulsor, Mark 50 Crab Cannon, Nano Blade, or Holographic Shield!
     */
    private static boolean onRenderArm(RenderArmEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        SuitState st = SuitStateManager.getClient(player.getId());
        if (st == null || !st.isSuitActive()) return false;

        IronManSuitModel model = FIRST_PERSON_MODELS.get(st.suit);
        if (model == null) return false;

        boolean right = event.getArm() == HumanoidArm.RIGHT;
        ModelPart arm = right ? model.rightArm : model.leftArm;
        model.resetAllPoses();
        model.applyPlayerSuitState(st, player.tickCount, true, true, true, true);
        arm.resetPose();
        arm.visible = true;
        arm.zRot = right ? 0.1f : -0.1f;

        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        if (right && (st.aiming || st.beamFireTicks > 0)) {
            ps.translate(-0.08f, 0.12f, -0.14f);
            ps.rotateDegrees(Axis.XP, -22.0f);
        }
        event.getNodeCollector().submitModelPart(arm, ps,
                RenderTypes.entityTranslucent(st.suit.baseTexture()),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY, null);
        ps.pushPose();
        ps.scale(1.006f, 1.006f, 1.006f);
        event.getNodeCollector().submitModelPart(arm, ps,
                RenderTypes.eyes(st.suit.glowTexture()),
                LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
        ps.popPose();
        ps.popPose();
        return true;
    }

    /**
     * Smoothly pitches the entire 3D Iron Man avatar horizontally during Supersonic Controlled Flight & Dive,
     * and spins 360° along the forward body axis during acrobatic Barrel Rolls!
     */
    private static void onRenderAvatarPre(RenderAvatarEvent.Pre event) {
        pushedFlightTransform = false;
        SuitState st = SuitStateManager.getClient(event.getState().id);
        if (st == null || !st.isSuitActive()) return;
        if (!st.flying && !st.diving && st.barrelRollTicks == 0) return;

        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        pushedFlightTransform = true;

        float bodyYaw = event.getState().bodyRot;
        float pitchTilt;
        if (st.diving) {
            pitchTilt = 115.0f;
        } else if (st.boosting) {
            pitchTilt = Mth.clamp(78.0f + event.getState().xRot * 0.65f, 35.0f, 125.0f);
        } else {
            pitchTilt = Mth.clamp(48.0f + event.getState().xRot * 0.5f, 20.0f, 90.0f);
        }

        ps.translate(0.0f, 0.9f, 0.0f);
        ps.rotateDegrees(Axis.YP, -bodyYaw);
        ps.rotateDegrees(Axis.XP, pitchTilt);
        if (st.barrelRollTicks != 0) {
            float sign = st.barrelRollTicks > 0 ? 1.0f : -1.0f;
            float prog = 1.0f - (Math.abs(st.barrelRollTicks) / 14.0f);
            ps.rotateDegrees(Axis.YP, sign * prog * 360.0f);
        }
        ps.rotateDegrees(Axis.YP, bodyYaw);
        ps.translate(0.0f, -0.9f, 0.0f);
    }

    private static void onRenderAvatarPost(RenderAvatarEvent.Post event) {
        if (pushedFlightTransform) {
            event.getPoseStack().popPose();
            pushedFlightTransform = false;
        }
    }

    private static void onComputeFov(ComputeFovModifierEvent event) {
        SuitState st = SuitStateManager.getClient(event.getPlayer().getId());
        if (st == null || !st.isSuitActive()) return;
        if (st.boosting) {
            event.setNewFovModifier(event.getNewFovModifier() * 1.18f);
        } else if (st.flying || st.diving) {
            event.setNewFovModifier(event.getNewFovModifier() * 1.08f);
        }
    }
}
