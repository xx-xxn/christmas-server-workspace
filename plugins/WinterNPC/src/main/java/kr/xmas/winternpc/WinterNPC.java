package kr.xmas.winternpc;

import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.entity.LookAnchor;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.java.JavaPlugin;

import kr.xmas.winternpc.NpcStore.Npc;
import kr.xmas.winternpc.NpcStore.Skin;
import kr.xmas.winternpc.NpcStore.Spot;

public final class WinterNPC extends JavaPlugin implements Listener {
    private static final double LOOK_RANGE_SQUARED = 3 * 3;

    private final Map<UUID, Mannequin> visible = new HashMap<>();
    private final Map<UUID, UUID> pendingSkins = new HashMap<>();
    private NpcStore store;
    private NamespacedKey entityKey;
    private final Set<UUID> travelling = new java.util.HashSet<>();
    private ShopMenu shopMenu;
    private RepairMenu repairMenu;
    private ShopMarket market;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        entityKey = new NamespacedKey(this, "npc-id");
        store = new NpcStore(getDataFolder().toPath().resolve("npcs.yml"));
        try {
            store.load();
        } catch (IOException | org.bukkit.configuration.InvalidConfigurationException | IllegalArgumentException error) {
            getLogger().log(Level.SEVERE, "NPC 저장 파일을 불러오지 못했습니다.", error);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        NpcCommands commands = new NpcCommands(this, store);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> commands.register(event.registrar()));
        getServer().getPluginManager().registerEvents(this, this);
        if (getServer().getPluginManager().isPluginEnabled("WinterEconomy")) {
            repairMenu = new RepairMenu(this, store);
            getServer().getPluginManager().registerEvents(repairMenu, this);
        }
        LandDeeds deeds = null;
        if (getServer().getPluginManager().isPluginEnabled("WorldGuard")
                && getServer().getPluginManager().isPluginEnabled("ItemsAdder")) {
            try {
                deeds = new LandDeeds(this);
                ChunkHousing housing = new ChunkHousing(this, deeds);
                getServer().getPluginManager().registerEvents(housing, this);
                getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
                    event.registrar().register("주택구역", "주택 구역 관리", housing.command(true));
                    event.registrar().register("집문서", "청크 소유권 확정", housing.command(false));
                });
            } catch (IOException | org.bukkit.configuration.InvalidConfigurationException error) {
                getLogger().log(Level.SEVERE, "집문서 저장 데이터를 불러오지 못했습니다.", error);
            }
        }
        if (getServer().getPluginManager().isPluginEnabled("WinterEconomy")
                && getServer().getPluginManager().isPluginEnabled("ItemsAdder")) {
            try {
                saveResource("shops.yml", false);
                ShopCatalog catalog = new ShopCatalog(getDataFolder().toPath().resolve("shops.yml").toFile());
                market = new ShopMarket(getDataFolder().toPath().resolve("shop-market.yml"));
                ShopLimits limits = new ShopLimits(getDataFolder().toPath().resolve("shop-limits.yml"));
                shopMenu = new ShopMenu(this, store, catalog, market, deeds, limits);
                getServer().getScheduler().runTaskTimer(this, () -> {
                    try { market.tick(); shopMenu.tickMarketStatus(); }
                    catch (IOException error) { getLogger().log(Level.WARNING, "상점 가격 기록을 저장하지 못했습니다.", error); }
                }, 20, 20);
                getServer().getPluginManager().registerEvents(shopMenu, this);
                getServer().getMessenger().registerIncomingPluginChannel(this, ShopMenu.CHANNEL, shopMenu);
                getServer().getMessenger().registerOutgoingPluginChannel(this, ShopMenu.CHANNEL);
                ShopCommands shopCommands = new ShopCommands(this, store, catalog, market, deeds, limits);
                getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                        event -> event.registrar().register("상점", "NPC 상점 상품 관리", shopCommands));
            } catch (IOException | org.bukkit.configuration.InvalidConfigurationException error) {
                getLogger().log(Level.WARNING, "상점 설정을 불러오지 못했습니다.", error);
            }
        }
        getServer().getScheduler().runTask(this, () -> store.all().forEach(this::show));
        getServer().getScheduler().runTaskTimer(this, this::trackNearbyPlayers, 5, 5);
        VendorSkins.install(this, store);
    }

    @Override
    public void onDisable() {
        if (shopMenu != null) shopMenu.closeAll();
        if (market != null) {
            try { market.save(); }
            catch (IOException error) { getLogger().log(Level.WARNING, "상점 가격 기록을 저장하지 못했습니다.", error); }
        }
        visible.values().forEach(Entity::remove);
        visible.clear();
        pendingSkins.clear();
    }

    boolean save(Npc npc, boolean delete, CommandSender sender) {
        Npc previous = store.get(npc.id());
        try {
            store.change(npc, delete);
        } catch (IOException error) {
            getLogger().log(Level.SEVERE, "NPC 설정 저장에 실패했습니다.", error);
            sender.sendMessage("NPC 설정을 저장하지 못했습니다. 서버 로그를 확인하세요.");
            return false;
        }
        if (delete) {
            pendingSkins.remove(npc.id());
            hide(npc.id());
        } else if (previous == null || !previous.spot().equals(npc.spot())) {
            hide(npc.id());
            show(npc);
        } else {
            Mannequin entity = visible.get(npc.id());
            if (entity == null || !entity.isValid()) {
                show(npc);
            } else {
                if (!previous.name().equals(npc.name())) entity.customName(Component.text(npc.name()));
                if (!Objects.equals(previous.skin(), npc.skin())) entity.setProfile(profile(npc.skin()));
                if (previous.looking() && !npc.looking()) {
                    entity.setRotation(npc.spot().yaw(), npc.spot().pitch());
                }
            }
        }
        return true;
    }

    private void show(Npc npc) {
        Mannequin current = visible.get(npc.id());
        if (current != null && current.isValid()) return;
        Spot spot = npc.spot();
        World world = getServer().getWorld(spot.world());
        if (world == null || !world.isChunkLoaded(spot.chunkX(), spot.chunkZ())) return;
        Mannequin mannequin = world.spawn(spot.in(world), Mannequin.class, entity -> {
            entity.getPersistentDataContainer().set(entityKey, PersistentDataType.STRING, npc.id().toString());
            entity.setPersistent(false);
            entity.setRemoveWhenFarAway(false);
            entity.setGravity(false);
            entity.setImmovable(true);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setCollidable(false);
            entity.customName(Component.text(npc.name()));
            entity.setCustomNameVisible(true);
            entity.setDescription(Component.empty());
            entity.setProfile(profile(npc.skin()));
        });
        mannequin.setRotation(spot.yaw(), spot.pitch());
        visible.put(npc.id(), mannequin);
    }

    private ResolvableProfile profile(Skin skin) {
        if (skin == null) return Mannequin.defaultProfile();
        return ResolvableProfile.resolvableProfile()
                .uuid(skin.profile()).name(skin.player())
                .addProperty(new ProfileProperty("textures", skin.texture(), skin.signature())).build();
    }

    private void hide(UUID id) {
        Mannequin entity = visible.remove(id);
        if (entity != null) entity.remove();
    }

    private void trackNearbyPlayers() {
        for (Npc npc : store.all()) {
            Mannequin entity = visible.get(npc.id());
            if (!npc.looking() || entity == null || !entity.isValid()) continue;
            Location origin = entity.getLocation();
            Player closest = null;
            double best = LOOK_RANGE_SQUARED;
            for (Player player : entity.getWorld().getPlayers()) {
                if (player.getGameMode() == GameMode.SPECTATOR) continue;
                double distance = origin.distanceSquared(player.getLocation());
                if (distance > best || (distance == best && closest != null)) continue;
                closest = player;
                best = distance;
            }
            if (closest == null) {
                entity.setRotation(npc.spot().yaw(), npc.spot().pitch());
            } else {
                Location target = closest.getEyeLocation();
                entity.lookAt(target.getX(), target.getY(), target.getZ(), LookAnchor.EYES);
            }
        }
    }

    void changeSkin(Npc npc, String account, CommandSender sender) {
        if (account == null) {
            pendingSkins.remove(npc.id());
            if (save(npc.skinned(null), false, sender)) sender.sendMessage(npc.name() + "의 기본 스킨을 복원했습니다.");
            return;
        }
        UUID request = UUID.randomUUID();
        pendingSkins.put(npc.id(), request);
        sender.sendMessage(account + " 계정의 스킨을 불러오는 중입니다.");
        Bukkit.createProfile(account).update().orTimeout(15, TimeUnit.SECONDS).whenComplete((result, error) -> {
            try {
                getServer().getScheduler().runTask(this, () -> {
                    if (!pendingSkins.remove(npc.id(), request)) return;
                    Npc current = store.get(npc.id());
                    if (current == null) return;
                    ProfileProperty property = error == null && result != null && result.getId() != null
                            ? result.getProperties().stream().filter(p -> p.getName().equals("textures") && p.isSigned())
                            .findFirst().orElse(null) : null;
                    if (property == null) {
                        sender.sendMessage("계정의 서명된 스킨을 가져오지 못했습니다. 닉네임이나 서버 인터넷 연결을 확인하세요.");
                        return;
                    }
                    Skin skin = new Skin(result.getName() == null ? account : result.getName(),
                            result.getId(), property.getValue(), property.getSignature());
                    if (save(current.skinned(skin), false, sender)) {
                        sender.sendMessage(current.name() + "의 스킨을 적용했습니다.");
                    }
                });
            } catch (IllegalPluginAccessException ignored) {
                // The server can disable the plugin while the profile request is in progress.
            }
        });
    }

    @EventHandler
    public void chunkLoaded(ChunkLoadEvent event) {
        var chunk = event.getChunk();
        getServer().getScheduler().runTask(this, () -> {
            if (!chunk.isLoaded()) return;
            store.all().stream().filter(npc -> inChunk(npc, chunk.getWorld(), chunk.getX(), chunk.getZ()))
                    .forEach(this::show);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void chunkUnloaded(ChunkUnloadEvent event) {
        var chunk = event.getChunk();
        store.all().stream().filter(npc -> inChunk(npc, chunk.getWorld(), chunk.getX(), chunk.getZ()))
                .forEach(npc -> hide(npc.id()));
    }

    private boolean inChunk(Npc npc, World world, int x, int z) {
        return npc.spot().world().equals(world.getUID()) && npc.spot().chunkX() == x && npc.spot().chunkZ() == z;
    }

    @EventHandler
    public void worldLoaded(WorldLoadEvent event) {
        getServer().getScheduler().runTask(this, () -> store.all().stream()
                .filter(npc -> npc.spot().world().equals(event.getWorld().getUID())).forEach(this::show));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void worldUnloaded(WorldUnloadEvent event) {
        store.all().stream().filter(npc -> npc.spot().world().equals(event.getWorld().getUID()))
                .forEach(npc -> hide(npc.id()));
    }

    @EventHandler(ignoreCancelled = true)
    public void protect(EntityDamageEvent event) {
        if (event.getEntity().getPersistentDataContainer().has(entityKey, PersistentDataType.STRING)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void interact(PlayerInteractEntityEvent event) {
        String id = event.getRightClicked().getPersistentDataContainer().get(entityKey, PersistentDataType.STRING);
        if (id == null) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        Npc npc = store.get(UUID.fromString(id));
        if (npc == null || npc.actions().isEmpty()) return;
        if (npc.actions().contains(NpcStore.Action.TRAVEL) && npc.destination() != null) {
            Player player = event.getPlayer();
            Location destination = MultiverseSpawns.spawn(this, npc.destination());
            if (destination == null) {
                player.sendMessage("목적지 월드가 로드되어 있지 않습니다.");
                return;
            }
            if (!travelling.add(player.getUniqueId())) return;
            player.teleportAsync(destination, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN)
                    .whenComplete((success, failure) -> getServer().getScheduler().runTask(this, () -> {
                        travelling.remove(player.getUniqueId());
                        if (player.isOnline()) player.sendMessage(failure == null && Boolean.TRUE.equals(success)
                                ? ("winter_spawn_new".equals(event.getPlayer().getWorld().getName()) ? "마을로 이동했습니다" : "야생 월드로 이동했습니다.") : "야생 월드로 이동하지 못했습니다.");
                    }));
            return;
        }
        if (repairMenu != null) {
            if (npc.actions().contains(NpcStore.Action.REPAIR)) {
                repairMenu.open(event.getPlayer(), npc);
                return;
            }
            repairMenu.clear(event.getPlayer());
        }
        if (shopMenu != null && shopMenu.open(event.getPlayer(), npc)) return;
        event.getPlayer().sendActionBar(Component.text("이 NPC의 기능은 아직 연결되지 않았습니다."));
    }
}
