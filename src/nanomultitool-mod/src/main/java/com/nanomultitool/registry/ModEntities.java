package com.nanomultitool.registry;

import com.nanomultitool.NanoMultiToolMod;
import com.nanomultitool.entity.NanoBoltEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, NanoMultiToolMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<NanoBoltEntity>> NANO_BOLT =
            ENTITIES.register("nano_bolt", () -> EntityType.Builder.<NanoBoltEntity>of(NanoBoltEntity::new, MobCategory.MISC)
                    .sized(0.45F, 0.45F)
                    .clientTrackingRange(80)
                    .updateInterval(1)
                    .build("nano_bolt"));

    private ModEntities() {
    }

    public static void register(IEventBus eventBus) {
        ENTITIES.register(eventBus);
    }
}
