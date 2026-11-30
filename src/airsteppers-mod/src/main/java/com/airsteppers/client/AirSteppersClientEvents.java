package com.airsteppers.client;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.client.model.AirSteppersBootsModel;
import com.airsteppers.client.model.WindMonsterModel;
import com.airsteppers.client.render.AirEntityRenderers;
import com.airsteppers.client.render.AirSteppersPlayerLayer;
import com.airsteppers.registry.ModEntities;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Registers client model layers, entity renderers, the player render layer,
 * and the [V] Wind Monster key mapping.
 */
@EventBusSubscriber(modid = AirSteppersMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AirSteppersClientEvents {
    public static final KeyMapping WIND_MONSTER_KEY = new KeyMapping(
            "key.airsteppers.wind_monster",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            "key.categories.airsteppers"
    );

    private AirSteppersClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(AirSteppersBootsModel.LAYER, AirSteppersBootsModel::createBodyLayer);
        event.registerLayerDefinition(WindMonsterModel.LAYER, WindMonsterModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.WIND_BLAST.get(), AirEntityRenderers.WindBlastRenderer::new);
        event.registerEntityRenderer(ModEntities.WIND_SLICE.get(), AirEntityRenderers.WindSliceRenderer::new);
        event.registerEntityRenderer(ModEntities.THROWN_WIND_BLOCK.get(), AirEntityRenderers.ThrownWindBlockRenderer::new);
        event.registerEntityRenderer(ModEntities.EXTRACTED_SOUL.get(), AirEntityRenderers.ExtractedSoulRenderer::new);
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skinModel : event.getSkins()) {
            if (event.getSkin(skinModel) instanceof PlayerRenderer playerRenderer) {
                playerRenderer.addLayer(new AirSteppersPlayerLayer(playerRenderer, event.getEntityModels()));
            }
        }
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(WIND_MONSTER_KEY);
    }
}
