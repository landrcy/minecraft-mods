package io.github.landrcy.minigames.arena;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;
import java.util.Optional;

/**
 * Axis-aligned 3D bounding box for an arena region (inclusive block coordinates).
 */
public record ArenaBounds(
        String worldName,
        int minX,
        int minY,
        int minZ,
        int maxX,
        int maxY,
        int maxZ
) {
    public ArenaBounds {
        Objects.requireNonNull(worldName, "worldName must not be null");
        if (worldName.isBlank()) {
            throw new IllegalArgumentException("worldName must not be blank");
        }
        int loX = Math.min(minX, maxX);
        int hiX = Math.max(minX, maxX);
        int loY = Math.min(minY, maxY);
        int hiY = Math.max(minY, maxY);
        int loZ = Math.min(minZ, maxZ);
        int hiZ = Math.max(minZ, maxZ);
        minX = loX;
        maxX = hiX;
        minY = loY;
        maxY = hiY;
        minZ = loZ;
        maxZ = hiZ;
    }

    public static ArenaBounds fromCorners(Location corner1, Location corner2) {
        Objects.requireNonNull(corner1, "corner1 must not be null");
        Objects.requireNonNull(corner2, "corner2 must not be null");
        World w1 = Objects.requireNonNull(corner1.getWorld(), "corner1 world must not be null");
        World w2 = Objects.requireNonNull(corner2.getWorld(), "corner2 world must not be null");
        if (!w1.getName().equals(w2.getName())) {
            throw new IllegalArgumentException("Arena corners must be in the same world");
        }
        return new ArenaBounds(
                w1.getName(),
                corner1.getBlockX(),
                corner1.getBlockY(),
                corner1.getBlockZ(),
                corner2.getBlockX(),
                corner2.getBlockY(),
                corner2.getBlockZ()
        );
    }

    public boolean containsBlock(String world, int x, int y, int z) {
        return worldName.equals(world)
                && x >= minX && x <= maxX
                && y >= minY && y <= maxY
                && z >= minZ && z <= maxZ;
    }

    public boolean contains(Block block) {
        if (block == null) {
            return false;
        }
        return containsBlock(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    public boolean contains(Location location) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        return containsBlock(
                location.getWorld().getName(),
                location.getBlockX(),
                location.getBlockY(),
                location.getBlockZ()
        );
    }

    public long volume() {
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }

    public void saveTo(ConfigurationSection section) {
        section.set("world", worldName);
        section.set("min.x", minX);
        section.set("min.y", minY);
        section.set("min.z", minZ);
        section.set("max.x", maxX);
        section.set("max.y", maxY);
        section.set("max.z", maxZ);
    }

    public static Optional<ArenaBounds> loadFrom(ConfigurationSection section) {
        if (section == null) {
            return Optional.empty();
        }
        String world = section.getString("world");
        if (world == null || world.isBlank()
                || !section.isConfigurationSection("min")
                || !section.isConfigurationSection("max")) {
            return Optional.empty();
        }
        return Optional.of(new ArenaBounds(
                world,
                section.getInt("min.x"),
                section.getInt("min.y"),
                section.getInt("min.z"),
                section.getInt("max.x"),
                section.getInt("max.y"),
                section.getInt("max.z")
        ));
    }

    public String formatShort() {
        return String.format("%s [%d,%d,%d -> %d,%d,%d]", worldName, minX, minY, minZ, maxX, maxY, maxZ);
    }
}
