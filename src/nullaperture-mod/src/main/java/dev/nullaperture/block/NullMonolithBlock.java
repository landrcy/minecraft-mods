package dev.nullaperture.block;

import dev.nullaperture.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Dead Null Monolith — rare, silent dark-glass anomaly hovering above a P-07 Phase Collapse pit.
 */
public class NullMonolithBlock extends Block {
    public NullMonolithBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        // Rare cold ambient shimmer particles orbiting silently
        if (random.nextInt(5) == 0) {
            double ox = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 2.4;
            double oy = pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 2.4;
            double oz = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 2.4;
            level.addParticle(ModRegistries.PARTICLE_VACUUM_SHIMMER.get(), ox, oy, oz,
                    (pos.getX() + 0.5 - ox) * 0.04,
                    (pos.getY() + 0.5 - oy) * 0.04,
                    (pos.getZ() + 0.5 - oz) * 0.04);
        }
        if (random.nextInt(45) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    ModRegistries.SOUND_REMNANT_HUM.get(), SoundSource.AMBIENT, 0.35f, 0.92f + random.nextFloat() * 0.12f, false);
        }
    }
}
