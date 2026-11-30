package com.airsteppers.registry;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.entity.ExtractedSoulEntity;
import com.airsteppers.entity.ThrownWindBlockEntity;
import com.airsteppers.entity.WindBlastEntity;
import com.airsteppers.entity.WindSliceEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, AirSteppersMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<WindBlastEntity>> WIND_BLAST =
            ENTITIES.register("wind_blast", () -> EntityType.Builder.<WindBlastEntity>of(WindBlastEntity::new, MobCategory.MISC)
                    .sized(0.7F, 0.7F)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build("wind_blast"));

    public static final DeferredHolder<EntityType<?>, EntityType<WindSliceEntity>> WIND_SLICE =
            ENTITIES.register("wind_slice", () -> EntityType.Builder.<WindSliceEntity>of(WindSliceEntity::new, MobCategory.MISC)
                    .sized(2.6F, 1.0F)
                    .clientTrackingRange(80)
                    .updateInterval(1)
                    .build("wind_slice"));

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownWindBlockEntity>> THROWN_WIND_BLOCK =
            ENTITIES.register("thrown_wind_block", () -> EntityType.Builder.<ThrownWindBlockEntity>of(ThrownWindBlockEntity::new, MobCategory.MISC)
                    .sized(0.95F, 0.95F)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build("thrown_wind_block"));

    public static final DeferredHolder<EntityType<?>, EntityType<ExtractedSoulEntity>> EXTRACTED_SOUL =
            ENTITIES.register("extracted_soul", () -> EntityType.Builder.<ExtractedSoulEntity>of(ExtractedSoulEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build("extracted_soul"));

    private ModEntities() {
    }

    public static void register(IEventBus eventBus) {
        ENTITIES.register(eventBus);
    }
}
