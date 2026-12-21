package kr.xmas.winternpc;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.managers.storage.StorageException;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import dev.lone.itemsadder.api.CustomStack;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

final class ChunkHousing implements Listener {
    private record Plot(UUID world, int x, int z) {
        static Plot at(Location point) {
            return new Plot(point.getWorld().getUID(), point.getBlockX() >> 4, point.getBlockZ() >> 4);
        }

        String id() { return "winterhousing_" + x + "_" + z; }
    }

    private record Request(UUID token, Plot plot, Location target, long expires) {}

    private final WinterNPC plugin;
    private final LandDeeds deeds;
    private final Map<UUID, Plot> starts = new HashMap<>();
    private final Map<UUID, Request> requests = new HashMap<>();

    ChunkHousing(WinterNPC plugin, LandDeeds deeds) {
        this.plugin = plugin;
        this.deeds = deeds;
    }

    BasicCommand command(boolean admin) {
        return (CommandSourceStack source, String[] args) -> {
            if (!(source.getSender() instanceof Player player)) return;
            if (admin) {
                if (player.isOp()) manage(player, args);
                else player.sendMessage("OP만 주택 구역을 관리할 수 있습니다.");
            } else if (args.length == 2) {
                confirm(player, args[0], args[1]);
            } else {
                player.sendMessage("집문서를 들고 구매할 청크의 바닥을 우클릭하세요.");
            }
        };
    }

    private void manage(Player player, String[] args) {
        if (args.length >= 2 && args[0].equals("월드")) {
            String name = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
            World world = plugin.getServer().getWorld(name);
            if (world == null || manager(world) == null) {
                player.sendMessage("WorldGuard를 사용할 수 있는 로드된 월드 이름을 입력하세요.");
                return;
            }
            plugin.getConfig().set("housing.allowed-world", world.getUID().toString());
            plugin.saveConfig();
            starts.clear();
            requests.clear();
            player.sendMessage(world.getName() + " 월드에서 보호 구역과 겹치지 않는 청크를 구매할 수 있습니다.");
            return;
        }
        Plot here = Plot.at(player.getLocation());
        if (args.length != 1) {
            player.sendMessage("/주택구역 월드 <월드 이름> | 소유해제");
            return;
        }
        switch (args[0]) {
            case "시작" -> {
                starts.put(player.getUniqueId(), here);
                player.sendMessage("주택 구역의 시작 청크를 지정했습니다.");
            }
            case "끝" -> {
                Plot start = starts.get(player.getUniqueId());
                if (start == null || !start.world().equals(here.world())) {
                    player.sendMessage("같은 월드에서 /주택구역 시작을 먼저 실행하세요.");
                    return;
                }
                var config = plugin.getConfig();
                config.set("housing.allowed-world", null);
                config.set("housing.area.world", here.world().toString());
                config.set("housing.area.min-x", Math.min(start.x(), here.x()));
                config.set("housing.area.max-x", Math.max(start.x(), here.x()));
                config.set("housing.area.min-z", Math.min(start.z(), here.z()));
                config.set("housing.area.max-z", Math.max(start.z(), here.z()));
                plugin.saveConfig();
                starts.remove(player.getUniqueId());
                player.sendMessage("두 모서리 사이를 주택 구역으로 설정했습니다.");
            }
            case "소유해제" -> reclaim(player, here);
            default -> player.sendMessage("/주택구역 월드 <월드 이름> | 소유해제");
        }
    }

    private boolean available(Plot plot) {
        var config = plugin.getConfig();
        String allowedWorld = config.getString("housing.allowed-world");
        if (allowedWorld != null) return plot.world().toString().equals(allowedWorld);
        return plot.world().toString().equals(config.getString("housing.area.world"))
                && plot.x() >= config.getInt("housing.area.min-x") && plot.x() <= config.getInt("housing.area.max-x")
                && plot.z() >= config.getInt("housing.area.min-z") && plot.z() <= config.getInt("housing.area.max-z");
    }

    private RegionManager manager(World world) {
        return WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(world));
    }

    private ProtectedCuboidRegion region(World world, Plot plot) {
        int x = plot.x() << 4, z = plot.z() << 4;
        return new ProtectedCuboidRegion(plot.id(), BlockVector3.at(x, world.getMinHeight(), z),
                BlockVector3.at(x + 15, world.getMaxHeight() - 1, z + 15));
    }

    private boolean clear(RegionManager regions, ProtectedRegion candidate) {
        return regions.getRegion(candidate.getId()) == null
                && regions.getApplicableRegions(candidate).getRegions().stream()
                .allMatch(existing -> existing.getId().equals(ProtectedRegion.GLOBAL_REGION));
    }

    private static boolean isDeed(ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        CustomStack custom = CustomStack.byItemStack(item);
        return custom != null && LandDeeds.ID.equals(custom.getNamespacedID());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void click(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || !isDeed(event.getItem()) || event.getClickedBlock() == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        Location target = event.getClickedBlock().getLocation().add(.5, .5, .5);
        Plot plot = Plot.at(target);
        World world = target.getWorld();
        RegionManager regions = manager(world);
        if (PlotLimit.full(regions, player)) return;
        if (!available(plot) || regions == null || !clear(regions, region(world, plot))) {
            player.sendMessage("이 청크는 주택 구역 밖이거나 이미 보호되어 있습니다.");
            return;
        }
        UUID token = UUID.randomUUID();
        requests.put(player.getUniqueId(), new Request(token, plot, target, System.nanoTime() + 30_000_000_000L));
        player.sendMessage(Component.text(world.getName() + " 청크 " + plot.x() + ", " + plot.z() + " · 집문서 1장 ")
                .append(Component.text("[구매 확정]", NamedTextColor.GREEN)
                        .clickEvent(ClickEvent.runCommand("/집문서 확인 " + token)))
                .append(Component.space())
                .append(Component.text("[취소]", NamedTextColor.RED)
                        .clickEvent(ClickEvent.runCommand("/집문서 취소 " + token))));
    }

    private void confirm(Player player, String action, String token) {
        Request request = requests.get(player.getUniqueId());
        if (request == null || !request.token().toString().equals(token)
                || System.nanoTime() - request.expires() >= 0) {
            player.sendMessage("처리할 청크 구매 요청이 없습니다.");
            return;
        }
        if (!action.equals("확인") && !action.equals("취소")) return;
        requests.remove(player.getUniqueId());
        if (action.equals("취소")) {
            player.sendMessage("청크 구매를 취소했습니다.");
            return;
        }
        Plot plot = request.plot();
        World world = player.getWorld();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!world.getUID().equals(plot.world()) || player.getLocation().distanceSquared(request.target()) > 64
                || !isDeed(item) || !available(plot)) {
            player.sendMessage("집문서를 들고 구매할 청크 가까이에서 다시 시도하세요.");
            return;
        }
        RegionManager regions = manager(world);
        if (PlotLimit.full(regions, player)) return;
        ProtectedCuboidRegion candidate = region(world, plot);
        if (regions == null || !clear(regions, candidate)) {
            player.sendMessage("다른 보호 구역이 있어 이 청크를 구매할 수 없습니다.");
            return;
        }
        candidate.getOwners().addPlayer(player.getUniqueId());
        regions.addRegion(candidate);
        try {
            regions.saveChanges();
        } catch (StorageException error) {
            regions.removeRegion(candidate.getId());
            plugin.getLogger().log(Level.WARNING, "청크 소유권을 저장하지 못했습니다.", error);
            player.sendMessage("청크를 저장하지 못했습니다. 집문서는 그대로입니다.");
            return;
        }
        player.getInventory().setItemInMainHand(item.getAmount() == 1 ? null : item.clone().subtract());
        player.sendMessage("청크 " + plot.x() + ", " + plot.z() + "의 소유권을 등록했습니다.");
    }

    private void reclaim(Player operator, Plot plot) {
        RegionManager regions = manager(operator.getWorld());
        ProtectedRegion region = regions == null ? null : regions.getRegion(plot.id());
        if (region == null || region.getOwners().getUniqueIds().size() != 1) {
            operator.sendMessage("현재 청크에서 회수할 집문서 소유권을 찾지 못했습니다.");
            return;
        }
        UUID owner = region.getOwners().getUniqueIds().iterator().next();
        regions.removeRegion(region.getId());
        try {
            regions.saveChanges();
            deeds.change(owner, -1);
        } catch (IOException | StorageException error) {
            regions.addRegion(region);
            try { regions.saveChanges(); } catch (StorageException rollback) { error.addSuppressed(rollback); }
            plugin.getLogger().log(Level.WARNING, "청크 회수 기록을 저장하지 못했습니다.", error);
            operator.sendMessage("이 청크의 회수 처리를 완료하지 못했습니다.");
            return;
        }
        requests.values().removeIf(request -> request.plot().equals(plot));
        operator.sendMessage("청크 소유권을 회수하고 이전 소유자의 다음 집문서 가격을 다시 계산했습니다.");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void move(PlayerMoveEvent event) {
        announce(event.getPlayer(), event.getFrom(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent event) {
        announce(event.getPlayer(), event.getFrom(), event.getTo());
    }

    private void announce(Player player, Location from, Location to) {
        if (to == null || to.getWorld() == null) return;
        Plot plot = Plot.at(to);
        if (plot.equals(Plot.at(from))) return;
        RegionManager regions = manager(to.getWorld());
        ProtectedRegion region = regions == null ? null : regions.getRegion(plot.id());
        if (region == null) return;
        var owners = region.getOwners().getUniqueIds();
        if (owners.isEmpty()) return;
        String name = Bukkit.getOfflinePlayer(owners.iterator().next()).getName();
        if (name != null) player.sendActionBar(Component.text("[" + name + "]님의 땅입니다."));
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        starts.remove(player);
        requests.remove(player);
    }
}
