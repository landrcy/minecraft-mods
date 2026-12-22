package dev.nullaperture.client;

import dev.nullaperture.ModRegistries;
import dev.nullaperture.NullApertureMod;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

public final class NullApertureClient {
    private NullApertureClient() {}

    @EventBusSubscriber(modid = NullApertureMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBusEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> ItemProperties.register(
                    ModRegistries.P07_DESIGNATOR.get(),
                    ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "charging"),
                    (stack, level, entity, seed) ->
                            (entity != null && entity.isUsingItem() && entity.getUseItem() == stack) ? 1.0f : 0.0f
            ));
        }

        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModRegistries.NULL_APERTURE_STRIKE.get(), NoopRenderer::new);
            event.registerEntityRenderer(ModRegistries.NULL_PYLON.get(), NullPylonRenderer::new);
            event.registerEntityRenderer(ModRegistries.TERRAIN_SLAB.get(), TerrainSlabRenderer::new);
        }

        @SubscribeEvent
        public static void onRegisterParticles(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(ModRegistries.PARTICLE_VOID_SHEAR.get(), NullApertureParticles.VoidShearProvider::new);
            event.registerSpriteSet(ModRegistries.PARTICLE_APERTURE_EMBER.get(), NullApertureParticles.ApertureEmberProvider::new);
            event.registerSpriteSet(ModRegistries.PARTICLE_VOXEL_ASH.get(), NullApertureParticles.VoxelAshProvider::new);
            event.registerSpriteSet(ModRegistries.PARTICLE_VACUUM_SHIMMER.get(), NullApertureParticles.VacuumShimmerProvider::new);
        }
    }

    @EventBusSubscriber(modid = NullApertureMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameBusEvents {
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            ClientStrikeDirector.tickClient();
            DevAutoCapture.onClientTick();
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientStrikeDirector.resetAll();
        }

        @SubscribeEvent
        public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
            float shake = ClientStrikeDirector.getShakeIntensity();
            if (shake > 0.01f) {
                float t = ClientStrikeDirector.getShakeTime() + (float) event.getPartialTick();
                // Heavy low-frequency seismic shake (grounded, weighty, not jittery buzz)
                float yawOff = Mth.sin(t * 1.45f) * shake * 0.85f;
                float pitchOff = Mth.cos(t * 1.85f) * shake * 1.15f;
                float rollOff = Mth.sin(t * 1.15f + 0.7f) * shake * 1.65f;
                event.setYaw(event.getYaw() + yawOff);
                event.setPitch(event.getPitch() + pitchOff);
                event.setRoll(event.getRoll() + rollOff);
            }
        }

        @SubscribeEvent
        public static void onRenderHand(RenderHandEvent event) {
            if (ClientStrikeDirector.shouldHideVanillaHud()) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onRenderGuiLayerPre(RenderGuiLayerEvent.Pre event) {
            NullApertureHud.onRenderGuiLayerPre(event);
        }

        @SubscribeEvent
        public static void onRenderGuiPost(RenderGuiEvent.Post event) {
            NullApertureHud.onRenderGuiPost(event);
            DevAutoCapture.onRenderGuiPost();
        }

        @SubscribeEvent
        public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
            float vac = ClientStrikeDirector.getVacuumDarkness();
            if (vac > 0.01f) {
                // Oppressive subtle dimming: cool slate-indigo dread during Dead Silence, snappy daylight return on Collapse
                float dim = 1.0f - vac * 0.56f;
                event.setRed(event.getRed() * dim * 0.88f);
                event.setGreen(event.getGreen() * dim * 0.92f);
                event.setBlue(event.getBlue() * dim * 1.04f);
            }
        }

        @SubscribeEvent
        public static void onRenderLevelStage(RenderLevelStageEvent event) {
            VoxelVfxRenderer.onRenderLevelStage(event);
        }
    }
}
