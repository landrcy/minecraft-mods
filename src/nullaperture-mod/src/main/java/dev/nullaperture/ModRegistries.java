package dev.nullaperture;

import dev.nullaperture.block.NullMonolithBlock;
import dev.nullaperture.entity.NullApertureStrikeEntity;
import dev.nullaperture.entity.NullPylonEntity;
import dev.nullaperture.entity.TerrainSlabEntity;
import dev.nullaperture.item.P07DesignatorItem;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModRegistries {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NullApertureMod.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NullApertureMod.MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NullApertureMod.MOD_ID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, NullApertureMod.MOD_ID);
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, NullApertureMod.MOD_ID);

    // Blocks
    public static final DeferredBlock<NullMonolithBlock> NULL_MONOLITH_BLOCK = BLOCKS.register("null_monolith",
            () -> new NullMonolithBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(35.0f, 1200.0f)
                    .sound(SoundType.AMETHYST)
                    .lightLevel(state -> 5)
                    .noOcclusion()));

    // Items
    public static final DeferredItem<P07DesignatorItem> P07_DESIGNATOR = ITEMS.register("p07_designator",
            () -> new P07DesignatorItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final DeferredItem<BlockItem> NULL_MONOLITH_ITEM = ITEMS.registerSimpleBlockItem("null_monolith", NULL_MONOLITH_BLOCK);

    // Entities
    public static final DeferredHolder<EntityType<?>, EntityType<NullApertureStrikeEntity>> NULL_APERTURE_STRIKE =
            ENTITIES.register("null_aperture_strike", () -> EntityType.Builder.<NullApertureStrikeEntity>of(
                    NullApertureStrikeEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f)
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .fireImmune()
                    .build("null_aperture_strike"));

    public static final DeferredHolder<EntityType<?>, EntityType<NullPylonEntity>> NULL_PYLON =
            ENTITIES.register("null_pylon", () -> EntityType.Builder.<NullPylonEntity>of(
                    NullPylonEntity::new, MobCategory.MISC)
                    .sized(1.4f, 5.5f)
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .fireImmune()
                    .build("null_pylon"));

    public static final DeferredHolder<EntityType<?>, EntityType<TerrainSlabEntity>> TERRAIN_SLAB =
            ENTITIES.register("terrain_slab", () -> EntityType.Builder.<TerrainSlabEntity>of(
                    TerrainSlabEntity::new, MobCategory.MISC)
                    .sized(2.5f, 2.5f)
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .fireImmune()
                    .build("terrain_slab"));

    // Custom synthesized sounds (zero recycled vanilla audio)
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_LOCK_TICK = registerSound("lock_tick");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_LOCK_CONFIRM = registerSound("lock_confirm");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_PYLON_IMPACT = registerSound("pylon_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_FIELD_IGNITE = registerSound("field_ignite");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_CONTAINMENT_DRONE = registerSound("containment_drone");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_ROCK_SHEAR = registerSound("rock_shear");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_VACUUM_DRAIN = registerSound("vacuum_drain");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_DETONATION_BOOM = registerSound("detonation_boom");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_FALLOUT_RUMBLE = registerSound("fallout_rumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_REMNANT_HUM = registerSound("remnant_hum");

    // 3 Custom Animated Particles + 1 Environmental VFX
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PARTICLE_VOID_SHEAR =
            PARTICLES.register("void_shear", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PARTICLE_APERTURE_EMBER =
            PARTICLES.register("aperture_ember", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PARTICLE_VOXEL_ASH =
            PARTICLES.register("voxel_ash", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PARTICLE_VACUUM_SHIMMER =
            PARTICLES.register("vacuum_shimmer", () -> new SimpleParticleType(true));

    private static DeferredHolder<SoundEvent, SoundEvent> registerSound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, name)));
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        PARTICLES.register(bus);
    }
}
