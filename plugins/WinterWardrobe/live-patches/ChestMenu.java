package kr.xmas.wardrobe;

import java.lang.reflect.*;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

public final class ChestMenu implements Listener {
    private static final Class<?> PLUGIN = WinterWardrobe.class;
    private static final Class<?> SLOT = nested("Slot");
    private static final Class<?> COSMETIC = nested("Cosmetic");
    private static final Class<?> TIER = nested("Tier");
    private static final Method MODEL = method("model", COSMETIC, boolean.class);
    private static final Method OWNS = method("owns", Player.class, COSMETIC);
    private static final Method EQUIPPED = method("equipped", Player.class, SLOT);
    private static final Method APPLY = method("lambda$show$15", COSMETIC, SLOT, Player.class);
    private static final Method CLEAR = method("lambda$show$16", SLOT, Player.class);
    private static final Method TOOL = method("lambda$show$12", COSMETIC, SLOT, Player.class);
    private static final Method CLEAR_TOOL = method("lambda$show$13", SLOT, Player.class);
    private static final Method EXCHANGE = method("lambda$show$14", COSMETIC, int.class, SLOT, Player.class);
    private static final Method FRAGMENTS = method("fragments", Player.class);
    private static final Field TYPE = field(COSMETIC, "slot");
    private static final Field RARITY = field(COSMETIC, "tier");
    private static final Field COST = field(PLUGIN, "exchangeCosts");
    private static final Object[] TABS = SLOT.getEnumConstants();
    private static final Material[] ICONS = {Material.LEATHER_HELMET, Material.ELYTRA, Material.IRON_PICKAXE, Material.AMETHYST_SHARD};

    public static void register(WinterWardrobe plugin) {
        Bukkit.getPluginManager().registerEvents(new ChestMenu(), plugin);
    }

    public static void open(WinterWardrobe plugin, Player player, Object tab) {
        var holder = new Menu(player.getUniqueId());
        var current = ((Enum<?>) tab).ordinal();
        String[] titles = {"머리", "등", "도구", "교환"};
        holder.inventory = Bukkit.createInventory(holder, 36, Component.text("치장 · " + titles[current]));
        for (int i = 0; i < TABS.length; i++) {
            Object next = TABS[i];
            holder.put(i, named(ICONS[i], titles[i]), () -> open(plugin, player, next));
        }
        Object equipped = current < 2 ? invoke(EQUIPPED, plugin, player, tab) : null;
        int cell = 9;
        for (Object cosmetic : COSMETIC.getEnumConstants()) {
            boolean owns = (boolean) invoke(OWNS, plugin, player, cosmetic);
            if (current == 3 && owns || current != 3 && (value(TYPE, cosmetic) != tab || !owns)) continue;
            var icon = (ItemStack) invoke(MODEL, null, cosmetic, false);
            if (current == 3) {
                int cost = (int) ((Map<?, ?>) value(COST, plugin)).get(value(RARITY, cosmetic));
                icon.lore(List.of(Component.text("교환 비용 " + cost + " 조각")));
                holder.put(cell++, icon, () -> invoke(EXCHANGE, plugin, cosmetic, cost, tab, player));
            } else {
                icon.lore(List.of(Component.text(equipped == cosmetic ? "적용 중" : "클릭하여 적용")));
                Method apply = current == 2 ? TOOL : APPLY;
                holder.put(cell++, icon, () -> invoke(apply, plugin, cosmetic, tab, player));
            }
        }
        if (current == 3) {
            holder.put(31, named(Material.AMETHYST_SHARD, "보유 조각 " + invoke(FRAGMENTS, plugin, player)), null);
        } else if (current == 2 || equipped != null) {
            Method clear = current == 2 ? CLEAR_TOOL : CLEAR;
            holder.put(31, named(Material.MILK_BUCKET, "치장 해제"), () -> invoke(clear, plugin, tab, player));
        }
        holder.put(35, named(Material.BARRIER, "닫기"), player::closeInventory);
        player.openInventory(holder.inventory);
    }

    @EventHandler public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !menu.owner.equals(player.getUniqueId())) return;
        if (!event.isLeftClick() || event.isShiftClick()) return;
        Runnable action = menu.actions.get(event.getRawSlot());
        if (action != null) Bukkit.getScheduler().runTask(WinterWardrobe.getPlugin(WinterWardrobe.class), () -> {
            if (player.getOpenInventory().getTopInventory().getHolder() == menu) action.run();
        });
    }

    @EventHandler public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) event.setCancelled(true);
    }

    private static ItemStack named(Material material, String name) {
        var item = new ItemStack(material);
        item.editMeta(meta -> meta.displayName(Component.text(name)));
        return item;
    }

    private static final class Menu implements InventoryHolder {
        private final UUID owner;
        private final Map<Integer, Runnable> actions = new HashMap<>();
        private Inventory inventory;
        private Menu(UUID owner) { this.owner = owner; }
        @Override public Inventory getInventory() { return inventory; }
        private void put(int slot, ItemStack icon, Runnable action) {
            inventory.setItem(slot, icon);
            if (action != null) actions.put(slot, action);
        }
    }

    private static Class<?> nested(String name) {
        try { return Class.forName(PLUGIN.getName() + "$" + name); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Method method(String name, Class<?>... parameters) {
        try { var m = PLUGIN.getDeclaredMethod(name, parameters); m.setAccessible(true); return m; }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Field field(Class<?> type, String name) {
        try { var f = type.getDeclaredField(name); f.setAccessible(true); return f; }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Object invoke(Method method, Object target, Object... args) {
        try { return method.invoke(target, args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Object value(Field field, Object target) {
        try { return field.get(target); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
}
