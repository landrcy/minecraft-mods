package com.nanomultitool.client;

import com.nanomultitool.NanoMultiToolMod;
import com.nanomultitool.registry.ModEntities;
import com.nanomultitool.registry.ModItems;
import com.nanomultitool.registry.ModParticles;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = NanoMultiToolMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NanoMultiToolClientEvents {
    private NanoMultiToolClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private NanoToolItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new NanoToolItemRenderer();
                }
                return this.renderer;
            }

            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack itemStack) {
                // Proper third-person Bow drawing pose & two-handed heavy weapon grip!
                if (entity.isUsingItem() && entity.getUseItem() == itemStack) {
                    return HumanoidModel.ArmPose.BOW_AND_ARROW;
                }
                return HumanoidModel.ArmPose.CROSSBOW_HOLD;
            }
        }, ModItems.NANO_MULTITOOL.get());
    }

    @SubscribeEvent
    public static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.NANO_BOLT.get(), NanoBoltRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.NANO_SHARD.get(), NanoParticlesClient.NanoShardParticle.Provider::new);
        event.registerSpriteSet(ModParticles.CRIMSON_STREAK.get(), NanoParticlesClient.CrimsonStreakParticle.Provider::new);
        event.registerSpriteSet(ModParticles.PLASMA_RING.get(), NanoParticlesClient.PlasmaRingParticle.Provider::new);
    }
}
