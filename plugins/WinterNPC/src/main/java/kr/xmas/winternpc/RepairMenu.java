package kr.xmas.winternpc;

import dev.lone.itemsadder.api.CustomStack;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import kr.xmas.wintereconomy.api.Economy;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.persistence.PersistentDataType;

final class RepairMenu implements Listener {
    private static final long DEFAULT_PRICE = 320;
    private final WinterNPC plugin;
    private final NpcStore store;
    private final NamespacedKey repairs;
    private final Map<UUID, Quote> pending = new HashMap<>();
    private final Map<UUID, EquipGuard> equipGuards = new HashMap<>();

    private record EquipGuard(int tick, int slot, ItemStack item) {}

    private record Quote(UUID npc, int slot, ItemStack item, long price, int chance, long completed) {}

    RepairMenu(WinterNPC plugin, NpcStore store) {
        this.plugin = plugin;
        this.store = store;
        repairs = new NamespacedKey(plugin, "completed_repairs");
    }

    void open(Player player, NpcStore.Npc npc) {
        clear(player);
        var inventory = player.getInventory();
        ItemStack item = inventory.getItemInMainHand();
        if (item.hasData(DataComponentTypes.EQUIPPABLE)) {
            equipGuards.put(player.getUniqueId(), new EquipGuard(Bukkit.getCurrentTick(),
                    inventory.getHeldItemSlot(), item.clone()));
        }
        if (item.getAmount() != 1 || !(item.getItemMeta() instanceof Damageable damage)) {
            player.sendMessage("수리할 장비 한 개를 주 손에 들어 주세요.");
            return;
        }
        int maximum = damage.hasMaxDamage() ? damage.getMaxDamage() : item.getType().getMaxDurability();
        if (maximum <= 0 || damage.isUnbreakable() || !damage.hasDamage()) {
            player.sendMessage("수리할 내구도가 없습니다.");
            return;
        }
        Economy economy = economy();
        OptionalLong balance = economy == null ? OptionalLong.empty() : economy.balance(player.getUniqueId());
        if (balance.isEmpty()) {
            player.sendMessage("현재 잔액을 확인할 수 없습니다.");
            return;
        }

        long completed = Math.max(0L, damage.getPersistentDataContainer()
                .getOrDefault(repairs, PersistentDataType.LONG, 0L));
        int missing = Math.min(maximum, damage.getDamage());
        long cost = price(fullPrice(item), missing, maximum);
        int chance = chance(completed);
        var quote = new Quote(npc.id(), inventory.getHeldItemSlot(), item.clone(), cost, chance, completed);
        List<DialogBody> body = List.of(
                DialogBody.item(item).build(),
                DialogBody.plainMessage(item.displayName()),
                DialogBody.plainMessage(Component.text("내구도 " + (maximum - missing) + "/" + maximum + " → " + maximum + "/" + maximum)),
                DialogBody.plainMessage(Component.text("수리 성공 확률 " + chance + "%")),
                DialogBody.plainMessage(Component.text("시도 비용 " + ShopTitle.won(cost) + " · 잔액 " + ShopTitle.won(balance.getAsLong()))),
                DialogBody.plainMessage(Component.text("실패하면 시도 비용이 소모됩니다.")));
        var options = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofSeconds(30)).build();
        ActionButton confirm = ActionButton.create(Component.text("수리하기"), null, 100,
                DialogAction.customClick((response, audience) -> {
                    if (audience instanceof Player clicked && clicked.getUniqueId().equals(player.getUniqueId())) {
                        plugin.getServer().getScheduler().runTask(plugin, () -> attempt(clicked, quote));
                    }
                }, options));
        ActionButton cancel = ActionButton.create(Component.text("취소"), null, 100,
                DialogAction.customClick((response, audience) -> {
                    if (audience instanceof Player clicked && clicked.getUniqueId().equals(player.getUniqueId())) {
                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            if (pending.get(clicked.getUniqueId()) == quote) clear(clicked);
                        });
                    }
                }, options));
        DialogBase base = DialogBase.builder(Component.text("대장장이 · 장비 수리")).body(body)
                .pause(false).afterAction(DialogBase.DialogAfterAction.CLOSE).build();
        pending.put(player.getUniqueId(), quote);
        player.showDialog(Dialog.create(builder -> builder.empty().base(base)
                .type(DialogType.confirmation(confirm, cancel))));
    }

    private void attempt(Player player, Quote quote) {
        UUID id = player.getUniqueId();
        if (!player.isOnline() || pending.get(id) != quote) return;
        pending.remove(id);
        NpcStore.Npc npc = store.get(quote.npc());
        if (npc == null || !npc.actions().contains(NpcStore.Action.REPAIR)
                || !npc.spot().world().equals(player.getWorld().getUID())
                || player.getLocation().distanceSquared(npc.spot().in(player.getWorld())) > 36) {
            player.sendMessage("대장장이에게 가까이 가서 다시 견적을 받아 주세요.");
            return;
        }
        var inventory = player.getInventory();
        ItemStack held = inventory.getItemInMainHand();
        if (quote.slot() != inventory.getHeldItemSlot() || !quote.item().equals(held)) {
            player.sendMessage("손에 든 장비가 바뀌었습니다. 다시 견적을 받아 주세요.");
            return;
        }
        ItemStack repaired = held.clone();
        Damageable meta = (Damageable) repaired.getItemMeta();
        meta.setDamage(0);
        long next = quote.completed() == Long.MAX_VALUE ? Long.MAX_VALUE : quote.completed() + 1;
        meta.getPersistentDataContainer().set(repairs, PersistentDataType.LONG, next);
        if (!repaired.setItemMeta(meta)) {
            player.sendMessage("장비 수리를 준비하지 못했습니다.");
            return;
        }
        Economy economy = economy();
        Economy.Result result = economy == null ? null : economy.withdraw(id, quote.price());
        if (result != Economy.Result.SUCCESS) {
            player.sendMessage(result == Economy.Result.INSUFFICIENT_FUNDS ? "잔액이 부족합니다." : "수리비를 결제하지 못했습니다.");
            return;
        }
        if (ThreadLocalRandom.current().nextInt(100) >= quote.chance()) {
            player.sendMessage("수리에 실패했습니다. 시도 비용 " + ShopTitle.won(quote.price()) + "이 소모되었습니다.");
            return;
        }
        inventory.setItemInMainHand(repaired);
        player.sendMessage("수리 완료 · " + ShopTitle.won(quote.price()) + " 결제 · 수리 성공 " + next + "회");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void preventEquipAfterBlacksmithClick(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick() || event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        EquipGuard guard = equipGuards.remove(player.getUniqueId());
        // The client can follow its entity click with a separate use-item packet.
        if (guard != null && Bukkit.getCurrentTick() - guard.tick() <= 2
                && player.getInventory().getHeldItemSlot() == guard.slot()
                && guard.item().equals(event.getItem())) {
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    void clear(Player player) {
        pending.remove(player.getUniqueId());
        equipGuards.remove(player.getUniqueId());
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        clear(event.getPlayer());
    }

    private Economy economy() {
        return plugin.getServer().getServicesManager().load(Economy.class);
    }

    private long fullPrice(ItemStack item) {
        var config = plugin.getConfig();
        var overrides = config.getConfigurationSection("repair.full-prices");
        long fallback = Math.clamp(config.getLong("repair.default-full-price", DEFAULT_PRICE), 1, Integer.MAX_VALUE);
        if (overrides == null) return fallback;
        long materialPrice = overrides.getLong(item.getType().getKey().toString(), fallback);
        if (plugin.getServer().getPluginManager().isPluginEnabled("ItemsAdder")) {
            CustomStack custom = CustomStack.byItemStack(item);
            if (custom != null) materialPrice = overrides.getLong(custom.getNamespacedID(), materialPrice);
        }
        return Math.clamp(materialPrice, 1, Integer.MAX_VALUE);
    }

    static int chance(long completed) {
        return 90 - 10 * (int) Math.min(completed, 4);
    }

    static long price(long fullPrice, int missing, int maximum) {
        return Math.ceilDiv(fullPrice * missing, maximum);
    }
}
