package com.starkarmory.registry;

import com.starkarmory.StarkArmoryMod;
import com.starkarmory.entity.IronManSentryEntity;
import com.starkarmory.entity.RepulsorBoltEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, StarkArmoryMod.MOD_ID);

    public static final RegistryObject<EntityType<IronManSentryEntity>> IRON_MAN_SENTRY =
            ENTITIES.register("iron_man_sentry",
                    () -> EntityType.Builder.<IronManSentryEntity>of(IronManSentryEntity::new, MobCategory.MISC)
                            .sized(0.65f, 1.85f)
                            .clientTrackingRange(12)
                            .updateInterval(2)
                            .fireImmune()
                            .build(ENTITIES.key("iron_man_sentry")));

    public static final RegistryObject<EntityType<RepulsorBoltEntity>> REPULSOR_BOLT =
            ENTITIES.register("repulsor_bolt",
                    () -> EntityType.Builder.<RepulsorBoltEntity>of(RepulsorBoltEntity::new, MobCategory.MISC)
                            .sized(0.35f, 0.35f)
                            .clientTrackingRange(8)
                            .updateInterval(1)
                            .fireImmune()
                            .build(ENTITIES.key("repulsor_bolt")));

    private ModEntities() {}
}
