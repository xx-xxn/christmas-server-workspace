package kr.xmas.wardrobe;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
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
import java.util.concurrent.ThreadLocalRandom;

public final class WinterWardrobe extends JavaPlugin implements Listener {
    private enum Slot {
        HEAD("머리"), BACK("등"), TOOL("도구"), EXCHANGE("교환");
        final String label;
        Slot(String label) { this.label = label; }
    }

    private enum Tier {
        COMMON("common", "일반", NamedTextColor.GRAY),
        RARE("rare", "희귀", NamedTextColor.AQUA),
        LEGENDARY("legendary", "전설", NamedTextColor.GOLD);

        final String key;
        final String label;
        final NamedTextColor color;
        Tier(String key, String label, NamedTextColor color) {
            this.key = key;
            this.label = label;
            this.color = color;
        }
    }

    private enum Cosmetic {
        TREE("tree_hat", "트리 모자", Slot.HEAD, .23, Tier.COMMON, null),
        HOOD("snowman_hood", "눈사람 후드", Slot.HEAD, .05, Tier.LEGENDARY, null),
        GIFT("gift_backpack", "선물 가방", Slot.BACK, 0, Tier.RARE, null),
        SWORD("star_sword", "별빛 빙결검", Slot.TOOL, 0, Tier.LEGENDARY, "_SWORD"),
        HOE("bell_hoe", "방울 서리 괭이", Slot.TOOL, 0, Tier.COMMON, "_HOE"),
        SHOVEL("snow_shovel", "눈꽃 삽", Slot.TOOL, 0, Tier.COMMON, "_SHOVEL"),
        AXE("fir_axe", "전나무 도끼", Slot.TOOL, 0, Tier.RARE, "_AXE"),
        PICKAXE("snowflake_pickaxe", "눈꽃 금장 곡괭이", Slot.TOOL, 0, Tier.RARE, "_PICKAXE"),
        ROD("aurora_rod", "오로라 낚싯대", Slot.TOOL, 0, Tier.LEGENDARY, "FISHING_ROD");

        final String id;
        final String label;
        final Slot slot;
        final double height;
        final Tier tier;
        final String toolType;

        Cosmetic(String id, String label, Slot slot, double height, Tier tier, String toolType) {
            this.id = id;
            this.label = label;
            this.slot = slot;
            this.height = height;
            this.tier = tier;
            this.toolType = toolType;
        }

        boolean matches(Material material) {
            return toolType != null && material.name().endsWith(toolType);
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
    private ToolExhibits exhibits;
    private NamespacedKey ownership;
    private NamespacedKey token;
    private NamespacedKey originalModel;
    private NamespacedKey fragments;
    private final Map<UUID, Object> spinning = new HashMap<>();
    private final EnumMap<Cosmetic, Integer> weights = new EnumMap<>(Cosmetic.class);
    private final EnumMap<Tier, Integer> duplicateRewards = new EnumMap<>(Tier.class);
    private final EnumMap<Tier, Integer> exchangeCosts = new EnumMap<>(Tier.class);
    private boolean validWeights;
    private static final String BOX = "cosmetic_crate";

    @Override public void onEnable() {
        ownership = new NamespacedKey(this, "owned");
        token = new NamespacedKey(this, "registration");
        originalModel = new NamespacedKey(this, "original_item_model");
        fragments = new NamespacedKey(this, "fragments");
        saveDefaultConfig();
        int total = 0;
        validWeights = true;
        for (var item : Cosmetic.values()) {
            int weight = getConfig().getInt("weights." + item.id, -1);
            validWeights &= weight >= 0 && weight <= 100;
            weights.put(item, weight);
            total += weight;
        }
        validWeights &= total == 100;
        if (!validWeights) getLogger().warning("치장 상자 확률 합계는 100이어야 합니다. 상자 개봉을 중지합니다.");
        for (var tier : Tier.values()) {
            duplicateRewards.put(tier, Math.clamp(getConfig().getInt("fragments." + tier.key + ".duplicate"), 1, 1000));
            exchangeCosts.put(tier, Math.clamp(getConfig().getInt("fragments." + tier.key + ".exchange"), 1, 1000));
        }
        exhibits = new ToolExhibits(this);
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
            if (sender instanceof Player player) {
                if (args.length == 0) show(player, Slot.HEAD);
                else if (args[0].equals("전시")) exhibitCommand(player, args);
                else player.sendMessage("/치장");
            }
            return true;
        }
        var item = args.length == 0 ? null : Cosmetic.find(args[0]);
        Player target = args.length == 2 ? Bukkit.getPlayerExact(args[1]) : sender instanceof Player p ? p : null;
        boolean crate = args.length > 0 && (args[0].equals("상자") || args[0].equals(BOX));
        if ((!crate && item == null) || target == null || args.length > 2) {
            sender.sendMessage("/치장지급 <상자|치장 ID> [플레이어]");
            return true;
        }
        if (!target.getInventory().addItem(crate ? crateStack() : stack(item, true)).isEmpty()) {
            sender.sendMessage("대상 플레이어의 인벤토리에 빈칸이 필요합니다.");
        } else {
            sender.sendMessage(target.getName() + "에게 " + (crate ? "치장 상자" : item.label + " 등록권") + "을 지급했습니다.");
        }
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equals("치장")) {
            if (!(sender instanceof Player player) || !ToolExhibits.canManage(player)) return List.of();
            if (args.length == 1) return "전시".startsWith(args[0]) ? List.of("전시") : List.of();
            if (!args[0].equals("전시")) return List.of();
            if (args.length == 2) {
                return java.util.stream.Stream.of("설치", "제거").filter(action -> action.startsWith(args[1])).toList();
            }
            if (args.length == 3 && args[1].equals("설치")) {
                return Arrays.stream(Cosmetic.values()).filter(item -> item.slot == Slot.TOOL)
                    .map(item -> item.id).filter(id -> id.startsWith(args[2])).toList();
            }
            return List.of();
        }
        if (!command.getName().equals("치장지급") || !sender.hasPermission("winterwardrobe.admin")) return List.of();
        if (args.length == 1) {
            return java.util.stream.Stream.concat(java.util.stream.Stream.of("상자", BOX),
                Arrays.stream(Cosmetic.values()).map(item -> item.id)).filter(id -> id.startsWith(args[0])).toList();
        }
        return args.length == 2 ? null : List.of();
    }

    private void exhibitCommand(Player player, String[] args) {
        if (!ToolExhibits.canManage(player)) {
            player.sendMessage("장비 전시를 관리할 권한이 없습니다.");
            return;
        }
        if (args.length == 2 && args[1].equals("제거")) {
            exhibits.set(player, null);
            return;
        }
        if (args.length == 3 && args[1].equals("설치")) {
            Cosmetic item = Cosmetic.find(args[2]);
            if (item != null && item.slot == Slot.TOOL) {
                exhibits.set(player, model(item, false));
                return;
            }
        }
        player.sendMessage("/치장 전시 설치 <장비 치장 ID> 또는 /치장 전시 제거");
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
        String id = meta.getPersistentDataContainer().get(token, PersistentDataType.STRING);
        boolean crate = BOX.equals(id);
        var item = Cosmetic.find(id);
        if (!crate && item == null) return;
        if (event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK && event.isCancelled()) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (crate) {
            draw(player, event.getItem());
            return;
        }
        if (owns(player, item)) {
            player.sendMessage("이미 등록한 치장입니다.");
            return;
        }
        grant(player, item);
        consume(player, event.getItem());
        player.sendMessage(item.label + " 치장을 등록했습니다.");
        show(player, item.slot);
    }

    private ItemStack crateStack() {
        ItemStack stack = new ItemStack(Material.PAPER);
        stack.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey(this, BOX));
            meta.displayName(Component.text("치장 상자", NamedTextColor.GOLD));
            meta.lore(List.of(Component.text("우클릭으로 치장 하나를 뽑습니다.")));
            meta.getPersistentDataContainer().set(token, PersistentDataType.STRING, BOX);
        });
        return stack;
    }

    private void consume(Player player, ItemStack stack) {
        ItemStack remaining = stack.clone();
        remaining.subtract();
        player.getInventory().setItemInMainHand(remaining);
    }

    private void grant(Player player, Cosmetic item) {
        var data = player.getPersistentDataContainer();
        int mask = data.getOrDefault(ownership, PersistentDataType.INTEGER, 0);
        data.set(ownership, PersistentDataType.INTEGER, mask | (1 << item.ordinal()));
    }

    private int fragments(Player player) {
        return player.getPersistentDataContainer().getOrDefault(fragments, PersistentDataType.INTEGER, 0);
    }

    private void draw(Player player, ItemStack stack) {
        if (!validWeights) {
            player.sendMessage("치장 상자 확률 설정을 확인해 주세요.");
            return;
        }
        UUID id = player.getUniqueId();
        Object animation = new Object();
        if (spinning.putIfAbsent(id, animation) != null) return;
        int roll = ThreadLocalRandom.current().nextInt(100);
        Cosmetic prize = null;
        for (var entry : weights.entrySet()) {
            roll -= entry.getValue();
            if (roll < 0) {
                prize = entry.getKey();
                break;
            }
        }
        Cosmetic result = Objects.requireNonNull(prize);
        boolean duplicate = owns(player, result);
        int reward = duplicate ? Math.min(Integer.MAX_VALUE - fragments(player), duplicateRewards.get(result.tier)) : 0;
        if (duplicate) {
            player.getPersistentDataContainer().set(fragments, PersistentDataType.INTEGER, fragments(player) + reward);
        } else {
            grant(player, result);
        }
        consume(player, stack);
        Component detail = Component.text(duplicate ? "중복 · 치장 조각 +" + reward : "/치장에서 적용", NamedTextColor.GRAY);
        player.sendMessage(Component.text(result.label + " 당첨 · ", result.tier.color).append(detail));
        var previews = weights.keySet().stream().filter(item -> weights.get(item) > 0).toList();
        for (int i = 0; i < 7; i++) {
            var preview = previews.get(ThreadLocalRandom.current().nextInt(previews.size()));
            getServer().getScheduler().runTaskLater(this, () -> {
                if (player.isOnline() && spinning.get(id) == animation) {
                    player.showTitle(Title.title(Component.text(preview.label, preview.tier.color),
                        Component.text("치장 추첨 중"), Title.Times.times(Duration.ZERO, Duration.ofMillis(350), Duration.ZERO)));
                }
            }, i * 4L + 1);
        }
        getServer().getScheduler().runTaskLater(this, () -> {
            if (spinning.remove(id, animation) && player.isOnline()) {
                player.showTitle(Title.title(Component.text(result.label, result.tier.color), detail));
            }
        }, 34);
    }

    private void changeTool(Player player, Cosmetic selection) {
        ItemStack stack = player.getInventory().getItemInMainHand();
        if (stack.getType().isAir() || (selection != null && !selection.matches(stack.getType()))) {
            player.sendMessage("해당 도구를 주 손에 들어 주세요.");
            return;
        }
        var meta = stack.getItemMeta();
        if (meta == null) return;
        var data = meta.getPersistentDataContainer();
        String saved = data.get(originalModel, PersistentDataType.STRING);
        if (selection == null) {
            if (saved == null) {
                player.sendMessage("주 손 도구에 적용된 치장이 없습니다.");
                return;
            }
            var current = meta.getItemModel();
            if (current != null && current.getNamespace().equals("winterwardrobe")) {
                meta.setItemModel(saved.isEmpty() ? null : NamespacedKey.fromString(saved));
            }
            data.remove(originalModel);
        } else {
            if (!owns(player, selection)) return;
            var current = meta.getItemModel();
            if (saved == null || current == null || !current.getNamespace().equals("winterwardrobe")) {
                data.set(originalModel, PersistentDataType.STRING, current == null ? "" : current.toString());
            }
            meta.setItemModel(new NamespacedKey(this, selection.id));
        }
        stack.setItemMeta(meta);
        player.getInventory().setItemInMainHand(stack);
        player.sendMessage(selection == null ? "도구 치장을 해제했습니다." : selection.label + " 외형을 적용했습니다.");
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
        var body = new ArrayList<DialogBody>();
        switch (slot) {
            case TOOL -> {
                body.add(DialogBody.plainMessage(Component.text("외형을 적용할 도구를 주 손에 들어 주세요.")));
                for (var item : Cosmetic.values()) {
                    if (item.slot == Slot.TOOL && owns(player, item)) {
                        buttons.add(button(player, screen, item.label, p -> {
                            changeTool(p, item);
                            show(p, slot);
                        }));
                    }
                }
                buttons.add(button(player, screen, "주 손 도구 치장 해제", p -> {
                    changeTool(p, null);
                    show(p, slot);
                }));
            }
            case EXCHANGE -> {
                body.add(DialogBody.plainMessage(Component.text("보유 치장 조각 " + fragments(player) + "개")));
                for (var item : Cosmetic.values()) {
                    if (owns(player, item)) continue;
                    int cost = exchangeCosts.get(item.tier);
                    buttons.add(button(player, screen, item.label + " · " + cost + "개", p -> {
                        if (!owns(p, item) && fragments(p) >= cost) {
                            grant(p, item);
                            p.getPersistentDataContainer().set(fragments, PersistentDataType.INTEGER, fragments(p) - cost);
                            p.sendMessage(item.label + " 치장을 교환했습니다.");
                        } else {
                            p.sendMessage("보유 조각과 치장 목록을 확인해 주세요.");
                        }
                        show(p, slot);
                    }));
                }
            }
            case HEAD, BACK -> {
                Cosmetic current = equipped(player, slot);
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
            }
        }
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
            render(player, Slot.HEAD);
            render(player, Slot.BACK);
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
        spinning.remove(id);
        var slots = displays.remove(id);
        if (slots != null) for (var rendered : slots.values()) rendered.display.remove();
    }
}
