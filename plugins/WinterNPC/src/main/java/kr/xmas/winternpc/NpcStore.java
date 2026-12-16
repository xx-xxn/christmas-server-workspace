package kr.xmas.winternpc;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class NpcStore {
    enum Action {
        TRAVEL("이동"), SHOP("상점"), REPAIR("수리");

        final String label;

        Action(String label) {
            this.label = label;
        }
    }

    record Spot(UUID world, String worldName, double x, double y, double z, float yaw, float pitch) {
        static Spot at(Location location, boolean inFront) {
            World world = location.getWorld();
            double x = location.getBlockX() + .5;
            double z = location.getBlockZ() + .5;
            float yaw = location.getYaw();
            if (inFront) {
                float axis = Math.round(yaw / 90f) * 90f;
                double radians = Math.toRadians(axis);
                x -= Math.round(Math.sin(radians));
                z += Math.round(Math.cos(radians));
                yaw = Location.normalizeYaw(axis + 180f);
            }
            return new Spot(world.getUID(), world.getName(), x, location.getY(), z, yaw, 0f);
        }

        Location in(World world) {
            return new Location(world, x, y, z, yaw, pitch);
        }

        int chunkX() { return (int) Math.floor(x) >> 4; }
        int chunkZ() { return (int) Math.floor(z) >> 4; }
    }

    record Skin(String player, UUID profile, String texture, String signature) {}

    record Npc(UUID id, String name, Spot spot, boolean looking, Skin skin, Set<Action> actions, String shop, String destination) {
        Npc {
            actions = Set.copyOf(actions);
        }

        Npc named(String name) { return new Npc(id, name, spot, looking, skin, actions, shop, destination); }
        Npc moved(Spot spot) { return new Npc(id, name, spot, looking, skin, actions, shop, destination); }
        Npc looking(boolean enabled) { return new Npc(id, name, spot, enabled, skin, actions, shop, destination); }
        Npc skinned(Skin skin) { return new Npc(id, name, spot, looking, skin, actions, shop, destination); }
        Npc destination(String world) {
            EnumSet<Action> updated = EnumSet.noneOf(Action.class);
            updated.addAll(actions);
            if (world == null) updated.remove(Action.TRAVEL);
            else updated.add(Action.TRAVEL);
            return new Npc(id, name, spot, looking, skin, updated, shop, world);
        }
        Npc configured(Set<Action> actions, String shop) { return new Npc(id, name, spot, looking, skin, actions, shop, destination); }
    }

    private final Path path;
    private final Map<UUID, Npc> entries = new LinkedHashMap<>();

    NpcStore(Path path) {
        this.path = path;
    }

    static String key(String name) {
        return name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    Collection<Npc> all() { return entries.values(); }
    Npc get(UUID id) { return entries.get(id); }

    Npc find(String name) {
        String key = key(name);
        return all().stream().filter(npc -> key(npc.name()).equals(key)).findFirst().orElse(null);
    }

    void load() throws IOException, InvalidConfigurationException {
        if (!Files.exists(path)) return;
        YamlConfiguration data = new YamlConfiguration();
        data.load(path.toFile());
        if (data.getInt("schema") != 1) throw new InvalidConfigurationException("지원하지 않는 NPC 저장 형식입니다.");
        ConfigurationSection nodes = data.getConfigurationSection("npcs");
        if (nodes == null) throw new InvalidConfigurationException("NPC 목록이 누락되었습니다.");
        for (String key : nodes.getKeys(false)) {
            ConfigurationSection node = nodes.getConfigurationSection(key);
            if (node == null) throw new InvalidConfigurationException("잘못된 NPC 항목: " + key);
            UUID id = UUID.fromString(key);
            Spot spot = new Spot(UUID.fromString(required(node, "world-id")), required(node, "world-name"),
                    node.getDouble("x"), node.getDouble("y"), node.getDouble("z"),
                    (float) node.getDouble("yaw"), (float) node.getDouble("pitch"));
            String name = required(node, "name");
            if (find(name) != null) throw new InvalidConfigurationException("중복 NPC 이름: " + name);
            if (!Double.isFinite(spot.x()) || !Double.isFinite(spot.y()) || !Double.isFinite(spot.z())
                    || !Float.isFinite(spot.yaw()) || !Float.isFinite(spot.pitch())) {
                throw new InvalidConfigurationException("잘못된 NPC 좌표: " + name);
            }
            EnumSet<Action> actions = EnumSet.noneOf(Action.class);
            for (String action : node.getStringList("actions")) actions.add(Action.valueOf(action));
            Skin skin = node.isConfigurationSection("skin")
                    ? new Skin(required(node, "skin.player"), UUID.fromString(required(node, "skin.profile")),
                    required(node, "skin.texture"), required(node, "skin.signature")) : null;
            entries.put(id, new Npc(id, name, spot, node.getBoolean("look-at-player"), skin, actions, node.getString("shop"), node.getString("destination-world")));
        }
    }

    private static String required(ConfigurationSection node, String key) throws InvalidConfigurationException {
        String value = node.getString(key);
        if (value == null || value.isBlank()) throw new InvalidConfigurationException("NPC 설정 누락: " + key);
        return value;
    }

    void change(Npc npc, boolean delete) throws IOException {
        Map<UUID, Npc> updated = new LinkedHashMap<>(entries);
        if (delete) updated.remove(npc.id());
        else updated.put(npc.id(), npc);

        YamlConfiguration data = new YamlConfiguration();
        data.set("schema", 1);
        ConfigurationSection nodes = data.createSection("npcs");
        for (Npc entry : updated.values()) write(nodes.createSection(entry.id().toString()), entry);
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "npcs-", ".tmp");
        try {
            data.save(temp.toFile());
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
        entries.clear();
        entries.putAll(updated);
    }

    private void write(ConfigurationSection node, Npc npc) {
        Spot spot = npc.spot();
        node.set("name", npc.name());
        node.set("world-id", spot.world().toString());
        node.set("world-name", spot.worldName());
        node.set("x", spot.x());
        node.set("y", spot.y());
        node.set("z", spot.z());
        node.set("yaw", spot.yaw());
        node.set("pitch", spot.pitch());
        node.set("look-at-player", npc.looking());
        node.set("actions", new ArrayList<>(npc.actions().stream().map(Action::name).sorted().toList()));
        node.set("shop", npc.shop());
        node.set("destination-world", npc.destination());
        if (npc.skin() != null) {
            node.set("skin.player", npc.skin().player());
            node.set("skin.profile", npc.skin().profile().toString());
            node.set("skin.texture", npc.skin().texture());
            node.set("skin.signature", npc.skin().signature());
        }
    }
}
