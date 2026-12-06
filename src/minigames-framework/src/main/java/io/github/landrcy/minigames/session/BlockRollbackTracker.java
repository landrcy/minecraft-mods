package io.github.landrcy.minigames.session;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tracks the original {@link BlockData} of every block modified during an active match
 * and restores them cleanly during {@code RESETTING}.
 */
public final class BlockRollbackTracker {

    private record BlockKey(String worldName, int x, int y, int z) {}

    private final Map<BlockKey, BlockData> originalBlocks = new LinkedHashMap<>();

    /**
     * Records a block's current state if this coordinate has not been recorded yet.
     */
    public void recordBeforeChange(Block block) {
        if (block == null) {
            return;
        }
        BlockKey key = new BlockKey(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        originalBlocks.computeIfAbsent(key, ignored -> block.getBlockData().clone());
    }

    /**
     * Records an explicit pre-change {@link BlockState} (useful for block-place events where
     * {@code event.getBlockReplacedState()} represents what existed before placement).
     */
    public void recordOriginalState(BlockState originalState) {
        if (originalState == null) {
            return;
        }
        BlockKey key = new BlockKey(
                originalState.getWorld().getName(),
                originalState.getX(),
                originalState.getY(),
                originalState.getZ()
        );
        originalBlocks.computeIfAbsent(key, ignored -> originalState.getBlockData().clone());
    }

    /**
     * Restores all recorded blocks to their pre-match {@link BlockData} without physics cascades.
     *
     * @return number of blocks restored
     */
    public int rollbackAll() {
        int restored = 0;
        for (Map.Entry<BlockKey, BlockData> entry : originalBlocks.entrySet()) {
            BlockKey key = entry.getKey();
            World world = Bukkit.getWorld(key.worldName());
            if (world == null) {
                continue;
            }
            world.getBlockAt(key.x(), key.y(), key.z()).setBlockData(entry.getValue(), false);
            restored++;
        }
        originalBlocks.clear();
        return restored;
    }

    public int trackedCount() {
        return originalBlocks.size();
    }

    public void clear() {
        originalBlocks.clear();
    }
}
