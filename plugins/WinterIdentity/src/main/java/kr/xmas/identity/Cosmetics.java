package kr.xmas.identity;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.TitlePart;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

final class Cosmetics implements Listener {
    private enum Tier {
        COMMON("일반", 0xC2CBD6, List.of("눈길산책", "겨울낚시", "선물포장", "쿠키굽기", "캐럴합창",
                "눈썰매꾼", "눈사람벗", "트리장식", "성탄종", "겨울우편", "사탕수집", "코코아", "털장갑", "눈발자국", "성탄손님")),
        RARE("희귀", 0x72D8FF, List.of("서리장인", "별빛배달", "루돌프벗", "북극사서", "황금리본",
                "호두병정", "은빛종탑", "전야등불", "산타조수", "트리수호")),
        LEGENDARY("전설", 0xFFD166, List.of("눈빛수호", "성탄첫별", "산타유산", "북극왕관", "빙룡의벗"));

        final String label;
        final TextColor color;
        final List<String> names;

        Tier(String label, int color, List<String> names) {
            this.label = label;
            this.color = TextColor.color(color);
            this.names = names;
        }
    }

    private record Title(String name, Tier tier) {
        Component display() { return Component.text("[" + name + "]", tier.color); }
    }
    private enum Reward {
        CRATE("칭호상자", "title_crate", "칭호 상자", Material.CHEST),
        COLOR("색상변경권", "nickname_color_ticket", "닉네임 색상 변경권", Material.NAME_TAG);

        final String command, id, label;
        final Material material;

        Reward(String command, String id, String label, Material material) {
            this.command = command;
            this.id = id;
            this.label = label;
            this.material = material;
        }
    }

    private record ColorTicket(int slot, ItemStack item) {}
    private static final List<Title> TITLES = titles();
    private static final int[] FRAME_TICKS = {0, 2, 4, 6, 9, 12, 16, 21, 27, 33, 41};
    private static final net.kyori.adventure.title.Title.Times SPIN_TIMES =
            net.kyori.adventure.title.Title.Times.times(Duration.ZERO, Duration.ofMillis(550), Duration.ZERO);
    private static final int[] LEGACY = {
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    };

    private final WinterIdentity plugin;
    private final NamespacedKey kind, owned, selected, color;
    private final Map<UUID, Object> screens = new HashMap<>();
    private final Map<UUID, BukkitTask> spinning = new HashMap<>();

    Cosmetics(WinterIdentity plugin) {
        this.plugin = plugin;
        kind = new NamespacedKey(plugin, "cosmetic_item");
        owned = new NamespacedKey(plugin, "owned_titles");
        selected = new NamespacedKey(plugin, "equipped_title");
        color = new NamespacedKey(plugin, "nickname_color");
    }

    private static List<Title> titles() {
        var result = new ArrayList<Title>();
        // Title IDs are one-based indexes in this list. Keep their order stable.
        for (Tier tier : Tier.values()) for (String name : tier.names) result.add(new Title(name, tier));
        return List.copyOf(result);
    }

    Component nickname(Player player) {
        return Component.text(plugin.nickname(player.getUniqueId()), TextColor.color(read(player, color, 0xFFFFFF)));
    }

    Component chatName(Player player, TextColor proposed) {
        return equipped(player).append(Component.text(plugin.nickname(player.getUniqueId()), proposed));
    }

    Component chatName(Player player) {
        return chatName(player, TextColor.color(read(player, color, 0xFFFFFF)));
    }

    private Component equipped(Player player) {
        int id = read(player, selected, 0);
        return id >= 1 && id <= TITLES.size()
                ? TITLES.get(id - 1).display().append(Component.space()) : Component.empty();
    }

    void give(Player player, String type) {
        for (Reward reward : Reward.values()) {
            if (!reward.command.equals(type)) continue;
            ItemStack item = new ItemStack(reward.material);
            item.editMeta(meta -> {
                meta.displayName(Component.text(reward.label, TextColor.color(0x72D8FF))
                        .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
                meta.getPersistentDataContainer().set(kind, PersistentDataType.STRING, reward.id);
            });
            if (player.getInventory().addItem(item).isEmpty()) player.sendMessage(reward.label + " 1개를 받았습니다.");
            else player.sendMessage("인벤토리 공간을 비워 주세요.");
            return;
        }
        player.sendMessage("/칭호지급 <칭호상자|색상변경권>");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void use(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick() || event.getHand() != EquipmentSlot.HAND || event.getItem() == null) return;
        var item = event.getItem();
        String id = item.getPersistentDataContainer().get(kind, PersistentDataType.STRING);
        if (id == null) return;
        if (event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK
                && (event.useInteractedBlock() == Event.Result.DENY || event.useItemInHand() == Event.Result.DENY)) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) return;
        if (Reward.CRATE.id.equals(id)) openCrate(player, item);
        if (Reward.COLOR.id.equals(id)) {
            var ticket = new ColorTicket(player.getInventory().getHeldItemSlot(), item.clone());
            showColor(player, ticket, "", null, "");
        }
    }

    private void openCrate(Player player, ItemStack box) {
        if (spinning.containsKey(player.getUniqueId())) {
            player.sendActionBar(Component.text("칭호 추첨이 끝난 뒤 다음 상자를 열어 주세요."));
            return;
        }
        int mask = read(player, owned, 0);
        if (Integer.bitCount(mask) >= TITLES.size()) {
            player.sendMessage("모든 칭호를 이미 모았습니다.");
            return;
        }
        int random = ThreadLocalRandom.current().nextInt(100);
        Tier tier = tier(random);
        var candidates = new ArrayList<Integer>();
        for (int i = 0; i < TITLES.size(); i++) {
            if (TITLES.get(i).tier() == tier && (mask & (1 << i)) == 0) candidates.add(i);
        }
        int newMask = mask;
        Title title;
        if (!candidates.isEmpty()) {
            int index = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
            newMask |= 1 << index;
            title = TITLES.get(index);
        } else {
            String duplicate = tier.names.get(ThreadLocalRandom.current().nextInt(tier.names.size()));
            title = new Title(duplicate, tier);
        }
        if (!save(player, owned, newMask, box)) return;
        spin(player, title, newMask == mask, 0, ThreadLocalRandom.current().nextInt(TITLES.size()));
    }

    private void spin(Player player, Title result, boolean duplicate, int frame, int start) {
        UUID id = player.getUniqueId();
        if (!player.isOnline()) {
            spinning.remove(id);
            return;
        }
        if (frame == FRAME_TICKS.length - 1) {
            spinning.remove(id);
            String subtitle = duplicate ? "이미 보유한 칭호입니다" : result.tier().label + " 칭호 획득!";
            player.showTitle(net.kyori.adventure.title.Title.title(result.display(), Component.text(subtitle),
                    net.kyori.adventure.title.Title.Times.times(Duration.ZERO, Duration.ofSeconds(2), Duration.ofMillis(400))));
            player.playSound(player.getLocation(), duplicate ? Sound.UI_BUTTON_CLICK : Sound.ENTITY_PLAYER_LEVELUP, .65f, 1.2f);
            player.sendMessage(result.display().append(Component.text(" · " + subtitle)));
            return;
        }
        Title candidate = TITLES.get((start + frame) % TITLES.size());
        player.sendTitlePart(TitlePart.TIMES, SPIN_TIMES);
        player.sendTitlePart(TitlePart.SUBTITLE, Component.text("칭호 추첨 중"));
        player.sendTitlePart(TitlePart.TITLE, candidate.display());
        int delay = FRAME_TICKS[frame + 1] - FRAME_TICKS[frame];
        BukkitTask next = plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> spin(player, result, duplicate, frame + 1, start), delay);
        spinning.put(id, next);
    }

    private static Tier tier(int roll) {
        return roll < 75 ? Tier.COMMON : roll < 97 ? Tier.RARE : Tier.LEGENDARY;
    }

    void showTitles(Player player, Tier filter) {
        Object screen = new Object();
        screens.put(player.getUniqueId(), screen);
        int mask = read(player, owned, 0);
        int current = read(player, selected, 0);
        var body = new ArrayList<DialogBody>();
        body.add(DialogBody.plainMessage(Component.text("장착 중 ").append(current == 0
                ? Component.text("없음") : equipped(player))));
        body.add(DialogBody.plainMessage(Component.text("보유 " + Integer.bitCount(mask) + " / " + TITLES.size())));
        var buttons = new ArrayList<ActionButton>();
        buttons.add(button(Component.text("전체"), player, screen, (p, response) -> showTitles(p, null)));
        for (Tier tier : Tier.values()) buttons.add(button(Component.text(tier.label, tier.color), player, screen,
                (p, response) -> showTitles(p, tier)));
        boolean found = false;
        for (int i = 0; i < TITLES.size(); i++) {
            Title title = TITLES.get(i);
            if ((mask & (1 << i)) == 0 || (filter != null && title.tier() != filter)) continue;
            found = true;
            int id = i + 1;
            Component label = title.display().append(Component.text(" · " + title.tier().label + (current == id ? " · 장착 중" : "")));
            buttons.add(current == id ? ActionButton.create(label, null, 155, null)
                    : button(label, player, screen, (p, response) -> equip(p, id, filter)));
        }
        if (!found) body.add(DialogBody.plainMessage(Component.text("이 목록에 보유한 칭호가 없습니다.")));
        if (current != 0) buttons.add(button(Component.text("칭호 해제"), player, screen, (p, response) -> equip(p, 0, filter)));
        show(player, "내 칭호", body, List.of(), buttons, "닫기", 2, screen);
    }

    private void equip(Player player, int id, Tier filter) {
        if (id != 0 && (read(player, owned, 0) & (1 << (id - 1))) == 0) return;
        if (save(player, selected, id, null)) plugin.apply(player);
        showTitles(player, filter);
    }

    private void showColor(Player player, ColorTicket ticket, String input, TextColor preview, String message) {
        Object screen = new Object();
        screens.put(player.getUniqueId(), screen);
        var body = new ArrayList<DialogBody>();
        body.add(DialogBody.plainMessage(Component.text("미리보기  ").append(preview == null
                ? chatName(player) : chatName(player, preview))));
        if (!message.isEmpty()) body.add(DialogBody.plainMessage(Component.text(message)));
        var field = DialogInput.text("color", Component.text("색상 코드 (#72D8FF 또는 &a)"))
                .initial(input).width(180).maxLength(7).build();
        var buttons = List.of(
                button(Component.text("미리보기"), player, screen,
                        (p, response) -> colorInput(p, ticket, response.getText("color"), false)),
                button(Component.text("적용"), player, screen,
                        (p, response) -> colorInput(p, ticket, response.getText("color"), true)));
        show(player, "닉네임 색상 변경권", body, List.of(field), buttons, "취소", 2, screen);
    }

    private void colorInput(Player player, ColorTicket ticket, String input, boolean apply) {
        var inventory = player.getInventory();
        if (inventory.getHeldItemSlot() != ticket.slot() || !ticket.item().equals(inventory.getItemInMainHand())) {
            screens.remove(player.getUniqueId());
            player.closeDialog();
            player.sendMessage("주 손에 변경권을 든 뒤 다시 사용해 주세요.");
            return;
        }
        String value = input == null ? "" : input.strip();
        TextColor parsed = parseColor(value);
        if (parsed == null || !apply) {
            showColor(player, ticket, value, parsed, parsed == null ? "#RRGGBB 또는 &0~&f 색상 코드를 입력해 주세요." : "");
            return;
        }
        screens.remove(player.getUniqueId());
        player.closeDialog();
        if (save(player, color, parsed.value(), inventory.getItemInMainHand())) {
            plugin.apply(player);
            player.sendMessage(Component.text("닉네임 색상을 변경했습니다 · ").append(nickname(player)));
        }
    }

    static TextColor parseColor(String value) {
        if (value.matches("#[0-9A-Fa-f]{6}")) return TextColor.fromHexString(value);
        if (value.matches("&[0-9A-Fa-f]")) return TextColor.color(LEGACY[Character.digit(value.charAt(1), 16)]);
        return null;
    }

    private void show(Player player, String title, List<DialogBody> body, List<DialogInput> inputs,
                      List<ActionButton> buttons, String exit, int columns, Object screen) {
        DialogBase base = DialogBase.builder(Component.text(title)).body(body).inputs(inputs).pause(false).build();
        var close = button(Component.text(exit), player, screen, (p, response) -> {
            screens.remove(p.getUniqueId());
            p.closeDialog();
        });
        player.showDialog(Dialog.create(builder -> builder.empty().base(base)
                .type(DialogType.multiAction(buttons, close, columns))));
    }

    private ActionButton button(Component label, Player player, Object screen,
            BiConsumer<Player, io.papermc.paper.dialog.DialogResponseView> action) {
        UUID id = player.getUniqueId();
        var options = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build();
        return ActionButton.create(label, null, 155, DialogAction.customClick((response, audience) -> {
            if (!(audience instanceof Player sender) || !id.equals(sender.getUniqueId())) return;
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (sender.isOnline() && screens.get(id) == screen) action.accept(sender, response);
            });
        }, options));
    }

    private int read(Player player, NamespacedKey key, int fallback) {
        return player.getPersistentDataContainer().getOrDefault(key, PersistentDataType.INTEGER, fallback);
    }

    private boolean save(Player player, NamespacedKey key, int value, ItemStack used) {
        var data = player.getPersistentDataContainer();
        Integer previous = data.get(key, PersistentDataType.INTEGER);
        var inventory = player.getInventory();
        ItemStack before = used == null ? null : used.clone();
        data.set(key, PersistentDataType.INTEGER, value);
        if (used != null) {
            if (used.getAmount() == 1) inventory.setItemInMainHand(null);
            else inventory.setItemInMainHand(used.asQuantity(used.getAmount() - 1));
        }
        try {
            player.saveData();
            return true;
        } catch (RuntimeException failure) {
            if (previous == null) data.remove(key);
            else data.set(key, PersistentDataType.INTEGER, previous);
            if (before != null) inventory.setItemInMainHand(before);
            plugin.getLogger().log(java.util.logging.Level.WARNING, "치장 정보 저장 실패", failure);
            player.sendMessage("저장하지 못했습니다. 잠시 뒤 다시 시도해 주세요.");
            return false;
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        screens.remove(id);
        BukkitTask task = spinning.remove(id);
        if (task != null) task.cancel();
    }
}
