package kr.xmas.wardrobe;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;

public final class WinterWardrobe extends JavaPlugin implements Listener {
    private enum Slot {
        HEAD("머리"), BACK("등");
        final String label;
        Slot(String label) { this.label = label; }
    }

    private enum Cosmetic {
        TREE("tree_hat", "트리 모자", Slot.HEAD, .23),
        HOOD("snowman_hood", "눈사람 후드", Slot.HEAD, .05),
        GIFT("gift_backpack", "선물 가방", Slot.BACK, 0);

        final String id;
        final String label;
        final Slot slot;
        final double height;

        Cosmetic(String id, String label, Slot slot, double height) {
            this.id = id;
            this.label = label;
            this.slot = slot;
            this.height = height;
        }

        static Cosmetic find(String id) {
            for (var item : values()) {
                if (item.id.equals(id)) return item;
            }
            return null;
        }
    }

    private record Rendered(Cosmetic cosmetic, ItemDisplay display) {}
    private final Map<UUID, EnumMap<Slot, Rendered>> displays = new HashMap<>();
    private final Map<UUID, Object> screens = new HashMap<>();
    private NamespacedKey ownership;
    private NamespacedKey token;

    @Override public void onEnable() {
        ownership = new NamespacedKey(this, "owned");
        token = new NamespacedKey(this, "registration");
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::render, 1, 1);
    }

    @Override public void onDisable() {
        for (var slots : displays.values()) {
            for (var rendered : slots.values()) rendered.display.remove();
        }
        displays.clear();
        screens.clear();
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equals("치장")) {
            if (sender instanceof Player player) show(player, Slot.HEAD);
            return true;
        }
        var item = args.length == 0 ? null : Cosmetic.find(args[0]);
        Player target = args.length == 2 ? Bukkit.getPlayerExact(args[1]) : sender instanceof Player p ? p : null;
        if (item == null || target == null || args.length > 2) {
            sender.sendMessage("/치장지급 <tree_hat|gift_backpack|snowman_hood> [플레이어]");
            return true;
        }
        if (!target.getInventory().addItem(stack(item, true)).isEmpty()) {
            sender.sendMessage("대상 플레이어의 인벤토리에 빈칸이 필요합니다.");
        } else {
            sender.sendMessage(target.getName() + "에게 " + item.label + " 등록권을 지급했습니다.");
        }
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!command.getName().equals("치장지급") || !sender.hasPermission("winterwardrobe.admin")) return List.of();
        if (args.length == 1) {
            return Arrays.stream(Cosmetic.values()).map(item -> item.id).filter(id -> id.startsWith(args[0])).toList();
        }
        return args.length == 2 ? null : List.of();
    }

    private static ItemStack model(Cosmetic item, boolean registration) {
        ItemStack stack = new ItemStack(Material.PAPER);
        var meta = stack.getItemMeta();
        meta.setItemModel(new NamespacedKey("winterwardrobe", item.id));
        meta.displayName(Component.text(item.label + (registration ? " 등록권" : "")));
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack stack(Cosmetic item, boolean registration) {
        ItemStack stack = model(item, registration);
        if (registration) stack.editMeta(meta -> {
            meta.getPersistentDataContainer().set(token, PersistentDataType.STRING, item.id);
            meta.lore(List.of(Component.text("우클릭하여 내 치장에 등록")));
        });
        return stack;
    }

    @EventHandler
    public void redeem(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick() || event.getHand() != EquipmentSlot.HAND || event.getItem() == null) return;
        var meta = event.getItem().getItemMeta();
        if (meta == null) return;
        var item = Cosmetic.find(meta.getPersistentDataContainer().get(token, PersistentDataType.STRING));
        if (item == null) return;
        if (event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK && event.isCancelled()) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (owns(player, item)) {
            player.sendMessage("이미 등록한 치장입니다.");
            return;
        }
        var data = player.getPersistentDataContainer();
        int mask = data.getOrDefault(ownership, PersistentDataType.INTEGER, 0);
        data.set(ownership, PersistentDataType.INTEGER, mask | (1 << item.ordinal()));
        ItemStack remaining = event.getItem().clone();
        remaining.subtract();
        player.getInventory().setItemInMainHand(remaining);
        player.sendMessage(item.label + " 치장을 등록했습니다.");
        show(player, item.slot);
    }

    private boolean owns(Player player, Cosmetic item) {
        int mask = player.getPersistentDataContainer().getOrDefault(ownership, PersistentDataType.INTEGER, 0);
        return (mask & (1 << item.ordinal())) != 0;
    }

    private NamespacedKey equippedKey(Slot slot) {
        return new NamespacedKey(this, slot == Slot.HEAD ? "head" : "back");
    }

    private Cosmetic equipped(Player player, Slot slot) {
        var item = Cosmetic.find(player.getPersistentDataContainer().get(equippedKey(slot), PersistentDataType.STRING));
        return item != null && item.slot == slot && owns(player, item) ? item : null;
    }

    private void show(Player player, Slot slot) {
        var screen = new Object();
        screens.put(player.getUniqueId(), screen);
        var buttons = new ArrayList<ActionButton>();
        for (var tab : Slot.values()) {
            buttons.add(button(player, screen, tab == slot ? "▸ " + tab.label : tab.label, p -> show(p, tab)));
        }
        Cosmetic current = equipped(player, slot);
        var body = new ArrayList<DialogBody>();
        body.add(DialogBody.plainMessage(Component.text(slot.label + " 치장 · " +
            (current == null ? "적용 중인 치장 없음" : current.label + " 적용 중"))));
        for (var item : Cosmetic.values()) {
            if (item.slot != slot || !owns(player, item)) continue;
            buttons.add(button(player, screen, item.label + (item == current ? " · 적용 중" : " · 적용"), p -> {
                if (owns(p, item)) p.getPersistentDataContainer().set(equippedKey(slot), PersistentDataType.STRING, item.id);
                show(p, slot);
            }));
        }
        if (current != null) buttons.add(button(player, screen, slot.label + " 치장 해제", p -> {
            p.getPersistentDataContainer().remove(equippedKey(slot));
            show(p, slot);
        }));
        var close = button(player, screen, "닫기", p -> {
            screens.remove(p.getUniqueId());
            p.closeDialog();
        });
        var base = DialogBase.builder(Component.text("내 치장")).body(body).pause(false).build();
        player.showDialog(Dialog.create(builder -> builder.empty().base(base).type(DialogType.multiAction(buttons, close, 2))));
    }

    private ActionButton button(Player viewer, Object screen, String text, Consumer<Player> action) {
        var options = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build();
        return ActionButton.create(Component.text(text), null, 125, DialogAction.customClick((response, audience) -> {
            if (!(audience instanceof Player player) || !player.getUniqueId().equals(viewer.getUniqueId())) return;
            getServer().getScheduler().runTask(this, () -> {
                if (player.isOnline() && screens.get(player.getUniqueId()) == screen) action.accept(player);
            });
        }, options));
    }

    private void render() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (var slot : Slot.values()) render(player, slot);
        }
    }

    private void render(Player player, Slot slot) {
        var slots = displays.get(player.getUniqueId());
        var rendered = slots == null ? null : slots.get(slot);
        Cosmetic item = equipped(player, slot);
        if (item == null || player.isDead() || player.isInvisible() || player.getGameMode() == GameMode.SPECTATOR) {
            if (rendered != null) {
                rendered.display.remove();
                slots.remove(slot);
                if (slots.isEmpty()) displays.remove(player.getUniqueId());
            }
            return;
        }
        Location location = pose(player, item);
        if (rendered == null || rendered.cosmetic != item || !rendered.display.isValid()
                || !rendered.display.getWorld().equals(player.getWorld())) {
            if (rendered != null) rendered.display.remove();
            ItemDisplay display = player.getWorld().spawn(location, ItemDisplay.class, spawned -> {
                spawned.setPersistent(false);
                spawned.setItemStack(stack(item, false));
                spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                spawned.setTeleportDuration(1);
                spawned.setViewRange(1.0f);
            });
            displays.computeIfAbsent(player.getUniqueId(), ignored -> new EnumMap<>(Slot.class))
                .put(slot, new Rendered(item, display));
        } else if (!rendered.display.getLocation().equals(location)) {
            rendered.display.teleport(location);
        }
    }

    private Location pose(Player player, Cosmetic item) {
        if (item.slot == Slot.HEAD) {
            Location eyes = player.getEyeLocation();
            double pitch = Math.toRadians(eyes.getPitch());
            double yaw = Math.toRadians(eyes.getYaw());
            return eyes.add(-Math.sin(yaw) * Math.sin(pitch) * item.height,
                Math.cos(pitch) * item.height, Math.cos(yaw) * Math.sin(pitch) * item.height);
        }
        Location body = player.getLocation();
        body.setYaw(player.getBodyYaw());
        body.setPitch(player.isGliding() || player.isSwimming() ? player.getPitch() + 90 : player.isSneaking() ? 25 : 0);
        double yaw = Math.toRadians(body.getYaw());
        double pitch = Math.toRadians(body.getPitch());
        double height = player.isSneaking() ? 1.04 : 1.30;
        if (player.isGliding() || player.isSwimming()) height = .39;
        double depth = .28;
        if (player.getInventory().getChestplate() != null &&
            player.getInventory().getChestplate().getType() == Material.ELYTRA) depth = .40;
        return body.add(Math.sin(yaw) * Math.cos(pitch) * depth,
            height + Math.sin(pitch) * depth, -Math.cos(yaw) * Math.cos(pitch) * depth);
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        screens.remove(id);
        var slots = displays.remove(id);
        if (slots != null) for (var rendered : slots.values()) rendered.display.remove();
    }
}
