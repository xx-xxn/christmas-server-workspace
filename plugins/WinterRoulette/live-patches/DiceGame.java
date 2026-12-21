package kr.xmas.roulette;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import kr.xmas.wintereconomy.api.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;

public final class DiceGame implements Listener {
    private static final String[] HORSES = {"1", "2", "3", "4", "5", "6"};
    private final WinterRoulette plugin;
    private final NamespacedKey station;
    private final NamespacedKey last;
    private final Method token;
    private final Method amount;
    private final Method id;
    private final Set<UUID> racing = new HashSet<>();

    private DiceGame(WinterRoulette plugin) throws ReflectiveOperationException {
        this.plugin = plugin;
        station = new NamespacedKey(plugin, "dice_station");
        last = new NamespacedKey(plugin, "last");
        token = WinterRoulette.class.getDeclaredMethod("token", ItemStack.class);
        token.setAccessible(true);
        amount = token.getReturnType().getDeclaredMethod("amount");
        id = token.getReturnType().getDeclaredMethod("id");
        amount.setAccessible(true);
        id.setAccessible(true);
    }

    public static void register(WinterRoulette plugin) {
        try {
            var race = new DiceGame(plugin);
            Bukkit.getPluginManager().registerEvents(race, plugin);
            Objects.requireNonNull(plugin.getCommand("주사위")).setExecutor(race::command);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private boolean command(org.bukkit.command.CommandSender sender, org.bukkit.command.Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (args.length != 1 || !args[0].equals("설치")) {
            player.sendMessage("주사위 기계를 우클릭하세요. 관리자 설치 명령은 /주사위 설치입니다.");
            return true;
        }
        if (!player.hasPermission("winterroulette.admin")) return true;
        var block = player.getTargetBlockExact(6);
        if (block == null || !block.getType().isSolid() || !block.getRelative(0, 1, 0).isEmpty()
                || !block.getRelative(0, 2, 0).isEmpty()) {
            player.sendMessage("위 두 칸이 빈 받침 블록을 바라봐 주세요.");
            return true;
        }
        var base = block.getLocation().add(0.5, 1, 0.5);
        if (!base.getWorld().getNearbyEntities(base.clone().add(0, 0.8, 0), 0.45, 1, 0.45,
                e -> e instanceof Interaction).isEmpty()) {
            player.sendMessage("이미 기계가 있는 위치입니다.");
            return true;
        }
        base.getWorld().spawn(base, Interaction.class, entity -> {
            entity.setInteractionWidth(0.95f);
            entity.setInteractionHeight(1.75f);
            entity.setResponsive(true);
            entity.getPersistentDataContainer().set(station, PersistentDataType.BYTE, (byte) 1);
        });
        var pedestal = base.clone().subtract(0.5, 0, 0.5);
        base.getWorld().spawn(pedestal, BlockDisplay.class, entity -> entity.setBlock(Material.CHISELED_QUARTZ_BLOCK.createBlockData()));
        base.getWorld().spawn(base.clone().add(0, 1.38, 0), ItemDisplay.class, entity -> {
            entity.setItemStack(new ItemStack(Material.QUARTZ));
            entity.setBillboard(Display.Billboard.CENTER);
        });
        base.getWorld().spawn(base.clone().add(0, 1.87, 0), TextDisplay.class, entity -> {
            entity.text(Component.text("눈빛마을 주사위", NamedTextColor.GOLD));
            entity.setBillboard(Display.Billboard.CENTER);
        });
        player.sendMessage("주사위 기계를 설치했습니다.");
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void interact(PlayerInteractEntityEvent event) {
        var machine = event.getRightClicked();
        if (!machine.getPersistentDataContainer().has(station, PersistentDataType.BYTE)) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        var player = event.getPlayer();
        var held = readToken(player.getInventory().getItemInMainHand());
        if (held == null) {
            player.sendMessage("룰렛 발급기의 토큰을 주 손에 들고 우클릭하세요.");
            return;
        }
        var view = new View(player.getUniqueId(), machine.getUniqueId(), held);
        view.inventory = Bukkit.createInventory(view, 27, Component.text("주사위 · 나올 눈 선택"));
        for (int i = 0; i < HORSES.length; i++) {
            var entry = icon(Material.PAPER, HORSES[i] + " · 6배");
            entry.lore(List.of(Component.text("토큰 " + held.amount() + "원 · 당첨 확률 1/6")));
            entry.setAmount(i + 1);
            view.inventory.setItem(10 + i, entry);
        }
        player.openInventory(view.inventory);
    }

    @EventHandler public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof View view)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !player.getUniqueId().equals(view.player)
                || view.running || event.isShiftClick() || !event.isLeftClick()) return;
        int slot = event.getRawSlot();
        if (slot < 10 || slot > 15) return;
        Bukkit.getScheduler().runTask(plugin, () -> start(player, view, slot - 10));
    }

    @EventHandler public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof View) event.setCancelled(true);
    }

    private void start(Player player, View view, int choice) {
        if (view.running || player.getOpenInventory().getTopInventory().getHolder() != view) return;
        var machine = Bukkit.getEntity(view.machine);
        var stack = player.getInventory().getItemInMainHand();
        if (machine == null || machine.getWorld() != player.getWorld()
                || machine.getLocation().distanceSquared(player.getLocation()) > 36
                || !view.token.equals(readToken(stack)) || !racing.add(view.player)) {
            player.sendMessage("기계 가까이에서 같은 토큰을 들고 다시 시도하세요.");
            return;
        }
        var arcade = Bukkit.getServicesManager().load(ArcadeEconomy.class);
        int winner = ThreadLocalRandom.current().nextInt(HORSES.length);
        long payout = winner == choice ? Math.multiplyExact(view.token.amount(), HORSES.length) : 0;
        if (arcade == null || arcade.redeem(view.player, view.token.id(), view.token.amount(), payout) != Economy.Result.SUCCESS) {
            racing.remove(view.player);
            player.sendMessage("토큰을 사용할 수 없습니다.");
            return;
        }
        view.running = true;
        player.getInventory().setItemInMainHand(stack.clone().subtract());
        String result = "주사위 결과 · " + HORSES[winner] + " · 지급 " + payout + "원";
        player.getPersistentDataContainer().set(last, PersistentDataType.STRING, result);
        new BukkitRunnable() {
            int frame;
            @Override public void run() {
                view.inventory.clear();
                int face = frame >= 20 ? winner + 1 : ThreadLocalRandom.current().nextInt(1, 7);
                var die = icon(Material.QUARTZ, "주사위 눈 " + face);
                die.setAmount(face);
                view.inventory.setItem(13, die);
                if (frame >= 20) view.inventory.setItem(22, icon(Material.GOLD_NUGGET, result));
                if (frame++ >= 20) {
                    racing.remove(view.player);
                    if (player.isOnline()) player.sendMessage(result);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0, 4);
    }

    private Token readToken(ItemStack stack) {
        try {
            Object record = token.invoke(plugin, stack);
            return record == null ? null : new Token((UUID) id.invoke(record), (long) amount.invoke(record));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ItemStack icon(Material material, String text) {
        var stack = new ItemStack(material);
        stack.editMeta(meta -> meta.displayName(Component.text(text)));
        return stack;
    }

    private record Token(UUID id, long amount) {}
    private static final class View implements InventoryHolder {
        private final UUID player;
        private final UUID machine;
        private final Token token;
        private Inventory inventory;
        private boolean running;
        private View(UUID player, UUID machine, Token token) {
            this.player = player;
            this.machine = machine;
            this.token = token;
        }
        @Override public Inventory getInventory() { return inventory; }
    }
}
