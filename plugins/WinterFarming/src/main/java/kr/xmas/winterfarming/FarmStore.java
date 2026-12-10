package kr.xmas.winterfarming;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class FarmStore {
    record Position(UUID worldId, int x, int y, int z) {
        static Position of(Block block) {
            return new Position(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }

        static Position parse(String value) {
            String[] parts = value.split(",");
            if (parts.length != 4) throw new IllegalArgumentException(value);
            return new Position(UUID.fromString(parts[0]), Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        }

        @Override public String toString() {
            return worldId + "," + x + "," + y + "," + z;
        }

        Position above() {
            return new Position(worldId, x, y + 1, z);
        }

        Block loadedBlock() {
            World world = Bukkit.getWorld(worldId);
            return world != null && world.isChunkLoaded(x >> 4, z >> 4) ? world.getBlockAt(x, y, z) : null;
        }
    }

    record Plant(Crop crop, int stage, long ticks) {}

    final Map<Position, Plant> beds = new HashMap<>();
    private final Path path;

    FarmStore(Path path) {
        this.path = path;
    }

    void load() throws IOException, InvalidConfigurationException {
        if (!Files.exists(path)) return;
        var data = new YamlConfiguration();
        data.load(path.toFile());
        if (data.getInt("schema") != 1) throw new InvalidConfigurationException("Unsupported farm data schema.");
        var entries = data.getConfigurationSection("beds");
        if (entries == null) return;
        for (String key : entries.getKeys(false)) {
            Position position = Position.parse(key);
            String crop = entries.getString(key + ".crop");
            if (crop == null) {
                beds.put(position, null);
                continue;
            }
            int stage = entries.getInt(key + ".stage");
            long ticks = entries.getLong(key + ".ticks");
            if (stage < 0 || stage > 3 || ticks < 0) throw new InvalidConfigurationException("Invalid crop state at " + key);
            beds.put(position, new Plant(Crop.valueOf(crop), stage, ticks));
        }
    }

    void save() throws IOException {
        var data = new YamlConfiguration();
        data.set("schema", 1);
        data.createSection("beds");
        beds.forEach((position, plant) -> {
            String key = "beds." + position;
            data.createSection(key);
            if (plant != null) {
                data.set(key + ".crop", plant.crop().name());
                data.set(key + ".stage", plant.stage());
                data.set(key + ".ticks", plant.ticks());
            }
        });
        Files.createDirectories(path.getParent());
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
        data.save(temporary.toFile());
        Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }
}
