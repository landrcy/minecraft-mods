package com.starkarmory.registry;

import com.starkarmory.StarkArmoryMod;
import com.starkarmory.block.SuitDisplayStandBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, StarkArmoryMod.MOD_ID);

    public static final RegistryObject<Block> SUIT_DISPLAY_STAND = BLOCKS.register("suit_display_stand",
            () -> new SuitDisplayStandBlock(BlockBehaviour.Properties.of()
                    .setId(BLOCKS.key("suit_display_stand"))
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 8.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 7)));

    private ModBlocks() {}
}
