package com.starkarmory.registry;

import com.starkarmory.StarkArmoryMod;
import com.starkarmory.block.SuitDisplayStandBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.Set;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, StarkArmoryMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<SuitDisplayStandBlockEntity>> SUIT_DISPLAY_STAND =
            BLOCK_ENTITIES.register("suit_display_stand",
                    () -> new BlockEntityType<>(
                            SuitDisplayStandBlockEntity::new,
                            Set.of(ModBlocks.SUIT_DISPLAY_STAND.get())
                    ));

    private ModBlockEntities() {}
}
