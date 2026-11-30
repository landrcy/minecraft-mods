package com.techhand.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.techhand.TechHandMod;
import com.techhand.client.model.RoboticHandModel;
import com.techhand.item.TechHandRigItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * Registers client model layers, third-person player render layers, keybinds,
 * and client tick animations/particles for the Tech Hand mod.
 */
public final class TechHandClientEvents {
    public static final KeyMapping TOGGLE_HANDS_KEY = new KeyMapping(
            "key.techhand.toggle_mode",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H,
            "key.categories.techhand"
    );

    private static final DustParticleOptions RADIOACTIVE_DUST =
            new DustParticleOptions(new Vector3f(0.22F, 1.0F, 0.25F), 0.65F);

    private TechHandClientEvents() {
    }

    @EventBusSubscriber(modid = TechHandMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBusEvents {
        @SubscribeEvent
        public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(RoboticHandModel.METAL_LAYER, RoboticHandModel::createMetalLayer);
            event.registerLayerDefinition(RoboticHandModel.GLASS_LAYER, RoboticHandModel::createGlassLayer);
        }

        @SubscribeEvent
        public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
            FirstPersonTechHandRenderer.clearCache();
            for (PlayerSkin.Model skinModel : event.getSkins()) {
                if (event.getSkin(skinModel) instanceof PlayerRenderer playerRenderer) {
                    playerRenderer.addLayer(new TechHandArmorLayer(playerRenderer, event.getEntityModels()));
                }
            }
        }

        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_HANDS_KEY);
        }
    }

    @EventBusSubscriber(modid = TechHandMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameBusEvents {
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null || mc.isPaused()) {
                return;
            }

            while (TOGGLE_HANDS_KEY.consumeClick()) {
                TechHandClientState.DisplayMode newMode = TechHandClientState.cycleDisplayMode();
                player.displayClientMessage(
                        Component.translatable(newMode.getTranslationKey()).withStyle(ChatFormatting.GREEN),
                        true
                );
            }

            boolean wearing = TechHandRigItem.isWearingRig(player);
            if (!wearing) {
                return;
            }

            TechHandClientState.tick(player.isSprinting(), player.swinging);

            // Spawn occasional subtle radioactive green particles near the left arm in third-person
            if (!mc.options.getCameraType().isFirstPerson() && player.tickCount % 6 == 0 && mc.level != null) {
                float bodyYawRad = player.yBodyRot * Mth.DEG_TO_RAD;
                // Left side vector relative to player body facing
                double leftX = Math.cos(bodyYawRad) * 0.42;
                double leftZ = Math.sin(bodyYawRad) * 0.42;
                double px = player.getX() + leftX + (player.getRandom().nextDouble() - 0.5) * 0.16;
                double py = player.getY() + 1.0 + (player.getRandom().nextDouble() - 0.5) * 0.20;
                double pz = player.getZ() + leftZ + (player.getRandom().nextDouble() - 0.5) * 0.16;
                mc.level.addParticle(RADIOACTIVE_DUST, px, py, pz, 0.0, 0.015, 0.0);
            }
        }
    }
}
