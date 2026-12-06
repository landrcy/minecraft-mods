package io.github.landrcy.minigames.arena;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;
import java.util.Optional;

/**
 * Immutable, world-name-backed spawn point that safely survives world reloads and YAML persistence.
 */
public record SpawnPoint(
        String worldName,
        double x,
        double y,
        double z,
        float yaw,
        float pitch
) {
    public SpawnPoint {
        Objects.requireNonNull(worldName, "worldName must not be null");
        if (worldName.isBlank()) {
            throw new IllegalArgumentException("worldName must not be blank");
        }
    }

    public static SpawnPoint fromLocation(Location location) {
        Objects.requireNonNull(location, "location must not be null");
        World world = Objects.requireNonNull(location.getWorld(), "location world must not be null");
        return new SpawnPoint(
                world.getName(),
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch()
        );
    }

    public Optional<Location> toLocation() {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return Optional.empty();
        }
        return Optional.of(new Location(world, x, y, z, yaw, pitch));
    }

    public void saveTo(ConfigurationSection section) {
        section.set("world", worldName);
        section.set("x", x);
        section.set("y", y);
        section.set("z", z);
        section.set("yaw", yaw);
        section.set("pitch", pitch);
    }

    public static Optional<SpawnPoint> loadFrom(ConfigurationSection section) {
        if (section == null) {
            return Optional.empty();
        }
        String world = section.getString("world");
        if (world == null || world.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new SpawnPoint(
                world,
                section.getDouble("x"),
                section.getDouble("y"),
                section.getDouble("z"),
                (float) section.getDouble("yaw", 0.0),
                (float) section.getDouble("pitch", 0.0)
        ));
    }

    public String formatShort() {
        return String.format("%s (%.1f, %.1f, %.1f)", worldName, x, y, z);
    }
}
