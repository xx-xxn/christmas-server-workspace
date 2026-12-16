package kr.xmas.christmaspets;

import dev.lone.itemsadder.api.CustomEntity;
import dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class ChristmasPets extends JavaPlugin implements Listener {
    private final Map<UUID, UUID> activePets = new HashMap<>();
    private final Map<UUID, String> activeTypes = new HashMap<>();
    private final Map<UUID, String> animationStates = new HashMap<>();
    private final Map<UUID, Long> animationLockUntil = new HashMap<>();
    private final Map<UUID, Long> lastPathUpdate = new HashMap<>();
    private final Set<String> validTypes = Set.of("rudolph", "snowman", "penguin", "santa", "nutcracker");

    private NamespacedKey ownerKey;
    private NamespacedKey typeKey;
    private NamespacedKey markerKey;
    private File dataFile;
    private YamlConfiguration data;
    private BukkitTask followTask;
    private volatile boolean itemsAdderReady;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ownerKey = new NamespacedKey(this, "owner");
        typeKey = new NamespacedKey(this, "pet_type");
        markerKey = new NamespacedKey(this, "christmas_pet");
        loadData();
        Bukkit.getPluginManager().registerEvents(this, this);
        itemsAdderReady = false;
        // ItemsAdder is a hard dependency and may have completed its first load
        // before this plugin registers its listener. Check the registry once on
        // the next server tick as a fallback; the load event handles later reloads.
        Bukkit.getScheduler().runTask(this, () -> {
            for (String type : validTypes) {
                if (CustomEntity.isInRegistry(entityId(type))) {
                    itemsAdderReady = true;
                    break;
                }
            }
        });
        followTask = Bukkit.getScheduler().runTaskTimer(this, this::tickFollowers, 20L,
                Math.max(5L, getConfig().getLong("settings.follow-interval-ticks", 10L)));
        getLogger().info("ChristmasPets enabled. ItemsAdder 4.0.18 API integration is active.");
    }

    @Override
    public void onDisable() {
        if (followTask != null) followTask.cancel();
        saveData();
    }

    private void loadData() {
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        dataFile = new File(getDataFolder(), "pets.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
        for (String ownerText : data.getKeys(false)) {
            try {
                UUID owner = UUID.fromString(ownerText);
                String entityText = data.getString(ownerText + ".active-entity");
                String type = data.getString(ownerText + ".active-type");
                if (entityText != null && !entityText.isBlank()) activePets.put(owner, UUID.fromString(entityText));
                if (type != null) activeTypes.put(owner, type);
            } catch (IllegalArgumentException ignored) {
                getLogger().warning("Ignoring invalid owner entry in pets.yml: " + ownerText);
            }
        }
    }

    private void saveData() {
        if (data == null) return;
        for (UUID owner : new HashSet<>(data.getKeys(false).stream().map(s -> {
            try { return UUID.fromString(s); } catch (IllegalArgumentException ex) { return null; }
        }).filter(Objects::nonNull).toList())) {
            data.set(owner + ".active-entity", null);
            data.set(owner + ".active-type", null);
        }
        for (Map.Entry<UUID, UUID> entry : activePets.entrySet()) {
            data.set(entry.getKey() + ".active-entity", entry.getValue().toString());
            data.set(entry.getKey() + ".active-type", activeTypes.get(entry.getKey()));
        }
        try {
            data.save(dataFile);
        } catch (IOException ex) {
            getLogger().severe("Could not save pets.yml: " + ex.getMessage());
        }
    }

    @EventHandler
    public void onItemsAdderLoad(ItemsAdderLoadDataEvent event) {
        itemsAdderReady = true;
        getLogger().info("ItemsAdder data loaded; ChristmasPets entity registry is ready.");
    }

    private boolean owns(UUID owner, String type) {
        return data.getStringList(owner + ".owned").contains(type);
    }

    private void grant(UUID owner, String type) {
        List<String> owned = new ArrayList<>(data.getStringList(owner + ".owned"));
        if (!owned.contains(type)) owned.add(type);
        data.set(owner + ".owned", owned);
        saveData();
    }

    private String displayName(String type) {
        return getConfig().getString("pets." + type + ".display-name", type);
    }

    private String entityId(String type) {
        return getConfig().getString("pets." + type + ".entity-id", "christmas_pets:" + type);
    }

    private Entity findActiveEntity(UUID owner) {
        UUID entityId = activePets.get(owner);
        if (entityId == null) return null;
        Entity entity = Bukkit.getEntity(entityId);
        if (entity != null && entity.isValid()) {
            String taggedOwner = entity.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
            if (owner.toString().equals(taggedOwner)) return entity;
        }

        // Recover an active pet after its entity chunk was unloaded or the server restarted.
        String worldName = data.getString(owner + ".world");
        if (worldName == null) return null;
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        int chunkX = data.getInt(owner + ".chunk-x");
        int chunkZ = data.getInt(owner + ".chunk-z");
        Chunk chunk = world.getChunkAt(chunkX, chunkZ);
        for (Entity candidate : chunk.getEntities()) {
            String candidateOwner = candidate.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
            if (owner.toString().equals(candidateOwner)) {
                activePets.put(owner, candidate.getUniqueId());
                return candidate;
            }
        }
        return null;
    }

    private void summon(Player player, String type) {
        if (!validTypes.contains(type)) {
            player.sendMessage("§c알 수 없는 펫 종류입니다.");
            return;
        }
        if (!owns(player.getUniqueId(), type)) {
            player.sendMessage("§c소유하지 않은 펫입니다. 관리자에게 지급을 요청하세요.");
            return;
        }
        Entity existing = findActiveEntity(player.getUniqueId());
        if (existing != null) {
            player.sendMessage("§e이미 펫이 소환되어 있습니다. 먼저 /펫 회수를 사용하세요.");
            return;
        }
        if (activePets.containsKey(player.getUniqueId())) {
            player.sendMessage("§c이전에 소환한 펫의 청크가 아직 로드되지 않았습니다. 기존 펫 위치를 확인한 뒤 회수하거나, 해당 청크를 로드하고 다시 시도하세요. 중복 소환은 방지했습니다.");
            return;
        }

        String id = entityId(type);
        if (!CustomEntity.isInRegistry(id)) {
            player.sendMessage("§cItemsAdder 엔티티가 등록되지 않았습니다: " + id);
            player.sendMessage("§7모델 변환 및 /iazip 적용을 먼저 완료하세요.");
            return;
        }

        Location spawnAt = player.getLocation().clone().add(player.getLocation().getDirection().multiply(-1.5));
        CustomEntity custom = CustomEntity.spawn(id, spawnAt);
        if (custom == null || custom.getEntity() == null) {
            player.sendMessage("§c펫 소환에 실패했습니다. ItemsAdder 엔티티 설정을 확인하세요.");
            return;
        }

        Entity entity = custom.getEntity();
        entity.getPersistentDataContainer().set(markerKey, PersistentDataType.BYTE, (byte) 1);
        entity.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, player.getUniqueId().toString());
        entity.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type);
        if (entity instanceof LivingEntity living) {
            // Respect the same damage-protection switch used by the event listener.
            living.setInvulnerable(getConfig().getBoolean("settings.protect-from-damage", true));
            living.setSilent(true);
        }
        if (entity instanceof Mob mob) {
            mob.setTarget(null);
            mob.setRemoveWhenFarAway(false);
            mob.setCanPickupItems(false);
        }

        UUID ownerId = player.getUniqueId();
        activePets.put(ownerId, entity.getUniqueId());
        activeTypes.put(ownerId, type);
        data.set(ownerId + ".world", entity.getWorld().getName());
        data.set(ownerId + ".chunk-x", entity.getLocation().getChunk().getX());
        data.set(ownerId + ".chunk-z", entity.getLocation().getChunk().getZ());
        saveData();
        playAnimation(custom, type, "idle");
        player.sendMessage("§a" + displayName(type) + " 펫을 소환했습니다!");
    }

    private void recall(Player player) {
        UUID owner = player.getUniqueId();
        Entity entity = findActiveEntity(owner);
        if (entity == null) {
            if (activePets.containsKey(owner)) {
                player.sendMessage("§c기존 펫 엔티티를 찾을 수 없습니다. 펫이 있는 청크를 로드한 뒤 다시 시도해주세요. 중복 방지를 위해 기록은 유지했습니다.");
                return;
            }
            player.sendMessage("§7현재 소환된 펫이 없습니다.");
            return;
        }
        entity.remove();
        UUID recalledEntityId = entity.getUniqueId();
        activePets.remove(owner);
        activeTypes.remove(owner);
        animationStates.remove(recalledEntityId);
        animationLockUntil.remove(recalledEntityId);
        data.set(owner + ".world", null);
        data.set(owner + ".chunk-x", null);
        data.set(owner + ".chunk-z", null);
        lastPathUpdate.remove(owner);
        saveData();
        player.sendMessage("§a펫을 회수했습니다.");
    }

    private void playAnimation(CustomEntity custom, String type, String state) {
        String animation = getConfig().getString("pets." + type + "." + state + "-animation");
        if (animation == null || animation.isBlank()) return;
        UUID entityId = custom.getEntity().getUniqueId();
        if (animation.equals(animationStates.get(entityId))) return;
        if (custom.hasAnimation(animation)) {
            custom.playAnimation(animation);
            animationStates.put(entityId, animation);
        }
    }

    private void tickFollowers() {
        for (Map.Entry<UUID, UUID> entry : new HashMap<>(activePets).entrySet()) {
            Player owner = Bukkit.getPlayer(entry.getKey());
            if (owner == null || !owner.isOnline()) continue;
            Entity entity = findActiveEntity(entry.getKey());
            if (entity == null) continue;
            String type = activeTypes.get(entry.getKey());
            if (type == null) continue;
            if (!owner.getWorld().equals(entity.getWorld())) {
                teleportBehind(entity, owner);
                persistEntityChunk(entry.getKey(), entity);
                continue;
            }

            double distanceSquared = entity.getLocation().distanceSquared(owner.getLocation());
            double stop = getConfig().getDouble("settings.stop-distance", 2.8);
            double teleport = getConfig().getDouble("settings.teleport-distance", 12.0);
            CustomEntity custom = CustomEntity.byAlreadySpawned(entity);

            boolean animationLocked = animationLockUntil.getOrDefault(entity.getUniqueId(), 0L) > System.currentTimeMillis();
            if (distanceSquared > teleport * teleport) {
                teleportBehind(entity, owner);
                if (custom != null && !animationLocked) playAnimation(custom, type, "idle");
                persistEntityChunk(entry.getKey(), entity);
                continue;
            }
            if (distanceSquared > stop * stop) {
                if (entity instanceof Mob mob) {
                    long now = System.currentTimeMillis();
                    long last = lastPathUpdate.getOrDefault(entry.getKey(), 0L);
                    if (now - last >= 750L) {
                        mob.getPathfinder().moveTo(owner.getLocation(), getConfig().getDouble("settings.follow-speed", 1.15));
                        lastPathUpdate.put(entry.getKey(), now);
                    }
                } else {
                    teleportBehind(entity, owner);
                }
                if (custom != null && !animationLocked) playAnimation(custom, type, "walk");
            } else {
                if (entity instanceof Mob mob) mob.getPathfinder().stopPathfinding();
                if (custom != null && !animationLocked) playAnimation(custom, type, "idle");
            }
            persistEntityChunk(entry.getKey(), entity);
        }
    }

    private void persistEntityChunk(UUID owner, Entity entity) {
        String worldName = entity.getWorld().getName();
        int chunkX = entity.getLocation().getChunk().getX();
        int chunkZ = entity.getLocation().getChunk().getZ();
        if (!Objects.equals(data.getString(owner + ".world"), worldName)
                || data.getInt(owner + ".chunk-x") != chunkX
                || data.getInt(owner + ".chunk-z") != chunkZ) {
            data.set(owner + ".world", worldName);
            data.set(owner + ".chunk-x", chunkX);
            data.set(owner + ".chunk-z", chunkZ);
            saveData();
        }
    }

    private void teleportBehind(Entity entity, Player owner) {
        Location destination = owner.getLocation().clone();
        double back = getConfig().getDouble("settings.teleport-behind-distance", 1.5);
        destination.subtract(owner.getLocation().getDirection().normalize().multiply(back));
        destination.setPitch(0);
        if (destination.getWorld() != null) {
            int safeY = destination.getWorld().getHighestBlockYAt(destination) + 1;
            destination.setY(Math.max(destination.getWorld().getMinHeight(), safeY));
        }
        CustomEntity custom = CustomEntity.byAlreadySpawned(entity);
        if (custom != null) custom.teleport(destination);
        else entity.teleport(destination);
    }

    @EventHandler
    public void onPetInteract(PlayerInteractEntityEvent event) {
        Entity entity = event.getRightClicked();
        String ownerText = entity.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        if (ownerText == null) return;
        event.setCancelled(true);
        if (!event.getPlayer().getUniqueId().toString().equals(ownerText)) return;
        String type = entity.getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
        CustomEntity custom = CustomEntity.byAlreadySpawned(entity);
        if (custom != null && type != null) {
            String animation = getConfig().getString("pets." + type + ".special-animation", "special");
            if (custom.hasAnimation(animation)) {
                custom.playAnimation(animation);
                animationStates.put(entity.getUniqueId(), animation);
                long lockMillis = Math.max(0L, getConfig().getLong("settings.special-animation-lock-ms", 1800L));
                animationLockUntil.put(entity.getUniqueId(), System.currentTimeMillis() + lockMillis);
            }
        }
    }

    @EventHandler
    public void onPetDamage(EntityDamageEvent event) {
        if (!getConfig().getBoolean("settings.protect-from-damage", true)) return;
        if (event.getEntity().getPersistentDataContainer().has(markerKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPetTarget(EntityTargetLivingEntityEvent event) {
        if (!getConfig().getBoolean("settings.protect-from-targeting", true)) return;
        if (event.getEntity().getPersistentDataContainer().has(markerKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPetDeath(EntityDeathEvent event) {
        String ownerText = event.getEntity().getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        if (ownerText == null) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        try {
            UUID owner = UUID.fromString(ownerText);
            if (event.getEntity().getUniqueId().equals(activePets.get(owner))) {
                animationStates.remove(event.getEntity().getUniqueId());
                animationLockUntil.remove(event.getEntity().getUniqueId());
                activePets.remove(owner);
                activeTypes.remove(owner);
                data.set(owner + ".world", null);
                data.set(owner + ".chunk-x", null);
                data.set(owner + ".chunk-z", null);
                saveData();
            }
        } catch (IllegalArgumentException ignored) {
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("목록") || args[0].equalsIgnoreCase("list")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("플레이어만 사용할 수 있습니다.");
                return true;
            }
            List<String> owned = data.getStringList(player.getUniqueId() + ".owned");
            player.sendMessage("§6보유한 크리스마스 펫: §f" + (owned.isEmpty() ? "없음" :
                    String.join(", ", owned.stream().map(this::displayName).toList())));
            return true;
        }

        if (args[0].equalsIgnoreCase("지급") || args[0].equalsIgnoreCase("give")) {
            if (!sender.hasPermission("christmaspets.admin")) {
                sender.sendMessage("§c권한이 없습니다.");
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage("§e사용법: /펫 지급 <플레이어> <rudolph|snowman|penguin|santa|nutcracker>");
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            String type = args[2].toLowerCase(Locale.ROOT);
            if (target == null || !validTypes.contains(type)) {
                sender.sendMessage("§c온라인 플레이어 또는 펫 종류를 확인하세요.");
                return true;
            }
            grant(target.getUniqueId(), type);
            sender.sendMessage("§a" + target.getName() + "에게 " + displayName(type) + " 펫을 지급했습니다.");
            target.sendMessage("§a" + displayName(type) + " 펫을 받았습니다! §f/펫 소환 " + type);
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("플레이어만 사용할 수 있습니다.");
            return true;
        }
        if (args[0].equalsIgnoreCase("소환") || args[0].equalsIgnoreCase("summon")) {
            if (args.length < 2) {
                player.sendMessage("§e사용법: /펫 소환 <rudolph|snowman|penguin|santa|nutcracker>");
                return true;
            }
            summon(player, args[1].toLowerCase(Locale.ROOT));
            return true;
        }
        if (args[0].equalsIgnoreCase("회수") || args[0].equalsIgnoreCase("recall")) {
            recall(player);
            return true;
        }
        player.sendMessage("§e사용법: /펫 목록, /펫 소환 <종류>, /펫 회수");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("목록", "소환", "회수", "지급");
        if (args.length == 2 && (args[0].equalsIgnoreCase("소환") || args[0].equalsIgnoreCase("summon"))) {
            if (!(sender instanceof Player player)) return List.of();
            return validTypes.stream().filter(t -> owns(player.getUniqueId(), t)).toList();
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("지급") || args[0].equalsIgnoreCase("give"))) {
            if (!sender.hasPermission("christmaspets.admin")) return List.of();
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("지급") || args[0].equalsIgnoreCase("give"))) {
            return validTypes.stream().toList();
        }
        return List.of();
    }
}
