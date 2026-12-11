package kr.xmas.winternpc;

import dev.lone.itemsadder.api.ItemsAdder;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import kr.xmas.wintereconomy.api.Economy;
import kr.xmas.winternpc.NpcStore.Action;
import kr.xmas.winternpc.NpcStore.Npc;
import kr.xmas.winternpc.ShopCatalog.Offer;
import kr.xmas.winternpc.ShopCatalog.Shop;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

final class ShopMenu implements Listener {
    private static final int SIZE = 54;
    private static final int CARD_ROWS = 4;
    private static final int PAGE_SIZE = CARD_ROWS * 2;
    private static final int MAX_QUANTITY = 64;
    private final WinterNPC plugin;
    private final NpcStore npcs;
    private final ShopCatalog catalog;

    private record Product(Offer offer, ItemStack sample, long held) {}
    private record Model(Shop shop, String title, int page, List<Product> cards,
                         Product selected, int quantity, long balance, boolean overlay) {}
    private static final class Screen implements InventoryHolder {
        final UUID player;
        final UUID npc;
        final Model model;
        Inventory inventory;
        boolean pending;

        Screen(UUID player, UUID npc, Model model) {
            this.player = player;
            this.npc = npc;
            this.model = model;
        }

        @Override public Inventory getInventory() { return inventory; }
    }

    ShopMenu(WinterNPC plugin, NpcStore npcs, ShopCatalog catalog) {
        this.plugin = plugin;
        this.npcs = npcs;
        this.catalog = catalog;
    }

    boolean open(Player player, Npc npc) {
        if (!npc.actions().contains(Action.SHOP)) return false;
        show(player, npc.id(), -1, null, 1);
        return true;
    }

    private Economy economy() {
        return plugin.getServer().getServicesManager().load(Economy.class);
    }

    private boolean closeEnough(Player player, Npc npc) {
        if (!npc.spot().world().equals(player.getWorld().getUID())) return false;
        return player.getLocation().distanceSquared(npc.spot().in(player.getWorld())) <= 36;
    }

    private void show(Player player, UUID id, int page, Offer selected, int quantity) {
        Npc npc = npcs.get(id);
        if (npc == null || !npc.actions().contains(Action.SHOP) || !closeEnough(player, npc)) {
            error(player, "상인 근처에서 이용해 주세요.");
            return;
        }
        Shop shop = catalog.forNpc(npc);
        if (shop == null) shop = catalog.editable(npc);
        Economy economy = economy();
        OptionalLong balance = economy == null ? OptionalLong.empty() : economy.balance(player.getUniqueId());
        if (!ItemsAdder.areItemsLoaded() || balance.isEmpty()) {
            error(player, "아이템 또는 계좌를 아직 불러오지 못했습니다.");
            return;
        }
        ItemStack[] storage = player.getInventory().getStorageContents();
        int lastPage = shop.offers().isEmpty() ? 0 : (shop.offers().lastKey() - 1) / PAGE_SIZE;
        int current = page < 0 ? firstVisiblePage(shop) : Math.min(page, lastPage);
        long firstSlot = (long) current * PAGE_SIZE + 1;
        List<Product> cards = new ArrayList<>(PAGE_SIZE);
        Product chosen = null;
        for (int index = 0; index < PAGE_SIZE; index++) {
            long slot = firstSlot + index;
            Offer offer = slot <= Integer.MAX_VALUE ? shop.offers().get((int) slot) : null;
            Product product = null;
            if (offer != null && offer.enabled()) {
                ItemStack sample = ShopInventory.sample(offer);
                if (sample != null) {
                    long held = ShopInventory.count(storage, offer.item(), sample);
                    product = new Product(offer, sample, held);
                }
            }
            cards.add(product);
            if (product != null && !offer.selling() && offer.equals(selected)) chosen = product;
        }
        boolean overlay = catalog.overlay();
        var model = new Model(shop, npc.name(), current, cards, chosen, quantity, balance.getAsLong(), overlay);
        var screen = new Screen(player.getUniqueId(), id, model);
        Component title = overlay ? title(model, lastPage + 1) : Component.text(npc.name());
        screen.inventory = Bukkit.createInventory(screen, SIZE, title);
        fill(screen.inventory, model, lastPage);
        player.openInventory(screen.inventory);
    }

    private int firstVisiblePage(Shop shop) {
        for (Offer offer : shop.offers().values()) {
            if (offer.enabled() && ShopInventory.sample(offer) != null) return (offer.slot() - 1) / PAGE_SIZE;
        }
        return 0;
    }

    private Component title(Model m, int pages) {
        Product selected = m.selected();
        var title = new ShopTitle(selected != null ? "confirm" : "market");
        title.line(8, 5, m.title(), NamedTextColor.WHITE, 111);
        if (selected == null) title.line(129, 5, "단가 원", ShopTitle.MUTED, 40);
        if (selected == null) {
            for (int i = 0; i < m.cards().size(); i++) {
                Product p = m.cards().get(i);
                if (p == null) continue;
                int x = 26 + (i % 2) * 90, y = 35 + (i / 2) * 18;
                boolean selling = p.offer().selling();
                long price = p.offer().price(selling);
                var actionColor = selling ? (p.held() == 0 ? ShopTitle.MUTED : ShopTitle.RED) : ShopTitle.GREEN;
                title.line(x, y, p.offer().label(), NamedTextColor.WHITE, 53);
                title.line(x, y + 8, compact(p.held()), ShopTitle.MUTED, 18);
                title.line(x + 18, y + 8, selling ? "판매" : "구매", actionColor, 18);
                title.line(x + 36, y + 8, compact(price), actionColor, 18);
            }
            if (m.cards().stream().allMatch(java.util.Objects::isNull)) title.line(14, 52, "거래 가능한 품목이 없습니다", ShopTitle.MUTED, 145);
            title.line(83, 110, "<", m.page() == 0 ? ShopTitle.MUTED : NamedTextColor.WHITE, 6)
                    .line(92, 110, (m.page() + 1) + "/" + pages, NamedTextColor.WHITE, 30)
                    .line(119, 110, ">", m.page() + 1 == pages ? ShopTitle.MUTED : NamedTextColor.WHITE, 6)
                    .line(151, 110, "닫기", NamedTextColor.WHITE, 18);
        } else {
            title.line(14, 34, selected.offer().label(), NamedTextColor.WHITE, 148)
                    .line(14, 42, "보유 " + selected.held() + "개", ShopTitle.MUTED, 147)
                    .line(8, 56, "-10", NamedTextColor.WHITE, 18).line(30, 56, "-1", NamedTextColor.WHITE, 12)
                    .line(117, 56, "+1", NamedTextColor.WHITE, 12).line(135, 56, "+10", NamedTextColor.WHITE, 18)
                    .line(14, 77, "수량 " + m.quantity() + "개", NamedTextColor.WHITE, 75)
                    .line(85, 77, totalText(selected.offer().buy(), m.quantity()), ShopTitle.GREEN, 82)
                    .line(8, 110, "뒤로", NamedTextColor.WHITE, 18)
                    .line(132, 110, "구매확정", ShopTitle.GREEN, 36);
        }
        if (selected == null) title.line(8, 110, ShopTitle.won(m.balance()), ShopTitle.GREEN, 68);
        return title.build();
    }

    private void fill(Inventory inventory, Model model, int lastPage) {
        if (model.selected() == null) {
            for (int i = 0; i < model.cards().size(); i++) {
                Product p = model.cards().get(i);
                if (p == null) continue;
                int icon = 9 + (i / 2) * 9 + (i % 2) * 5;
                inventory.setItem(icon, productIcon(p));
                if (!model.overlay()) {
                    Material material = p.offer().selling() ? (p.held() == 0 ? Material.GRAY_DYE : Material.RED_DYE)
                            : Material.LIME_DYE;
                    inventory.setItem(icon + 2, button(material, (p.offer().selling() ? "판매 " : "구매 ")
                            + ShopTitle.won(p.offer().price(p.offer().selling()))));
                }
            }
            if (model.overlay()) return;
            inventory.setItem(45, button(Material.GOLD_NUGGET, "잔액 " + ShopTitle.won(model.balance())));
            if (model.page() > 0) inventory.setItem(49, button(Material.ARROW, "이전 페이지"));
            if (model.page() < lastPage) inventory.setItem(51, button(Material.ARROW, "다음 페이지"));
            inventory.setItem(53, button(Material.BARRIER, "닫기"));
        } else {
            ItemStack item = productIcon(model.selected());
            item.editMeta(meta -> {
                var lines = new ArrayList<>(meta.lore() == null ? List.<Component>of() : meta.lore());
                lines.add(Component.text("수량 " + model.quantity() + "개"));
                lines.add(Component.text("총액 " + totalText(model.selected().offer().buy(), model.quantity()), ShopTitle.GREEN));
                meta.lore(lines);
            });
            inventory.setItem(22, item);
            if (model.overlay()) return;
            inventory.setItem(18, button(Material.RED_DYE, "-10개"));
            inventory.setItem(19, button(Material.ORANGE_DYE, "-1개"));
            inventory.setItem(24, button(Material.LIME_DYE, "+1개"));
            inventory.setItem(25, button(Material.GREEN_DYE, "+10개"));
            inventory.setItem(45, button(Material.ARROW, "뒤로"));
            inventory.setItem(53, button(Material.EMERALD, "구매 확정"));
        }
    }

    private ItemStack productIcon(Product p) {
        ItemStack item = p.sample().clone();
        item.setAmount(1);
        item.editMeta(meta -> {
            String grade = p.offer().grade();
            meta.displayName(Component.text((grade.isEmpty() ? "" : grade + " ") + p.offer().label()));
            meta.lore(List.of(Component.text("슬롯 " + p.offer().slot(), ShopTitle.MUTED),
                    Component.text("보유 " + p.held() + "개", ShopTitle.MUTED),
                    Component.text(p.offer().selling() ? "개당 판매 " : "개당 구매 ")
                            .append(Component.text(ShopTitle.won(p.offer().price(p.offer().selling())), ShopTitle.GREEN))));
        });
        return item;
    }

    private ItemStack button(Material material, String label) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> meta.displayName(Component.text(label)));
        return item;
    }

    private String compact(long amount) {
        if (amount < 1000) return Long.toString(amount);
        if (amount < 10000) return (amount / 1000) + "k+";
        if (amount < 100000) return (amount / 1000) + "k";
        if (amount < 1000000) return "<1M";
        if (amount < 100000000) return (amount / 1000000) + "M";
        return "+++";
    }

    private String totalText(long price, int quantity) {
        return price > Long.MAX_VALUE / quantity ? "금액 한도 초과" : ShopTitle.won(price * quantity);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Screen screen)) return;
        boolean blocked = event.isCancelled();
        event.setCancelled(true);
        if (blocked || !(event.getWhoClicked() instanceof Player player) || !screen.player.equals(player.getUniqueId())
                || event.getRawSlot() < 0 || event.getRawSlot() >= SIZE || screen.pending
                || (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT)) return;
        screen.pending = true;
        int slot = event.getRawSlot();
        Bukkit.getScheduler().runTask(plugin, () -> {
            screen.pending = false;
            if (!player.isOnline() || player.getOpenInventory().getTopInventory().getHolder(false) != screen) return;
            handle(player, screen, slot);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Screen) event.setCancelled(true);
    }

    private void handle(Player player, Screen screen, int slot) {
        Model m = screen.model;
        if (m.selected() == null) {
            switch (slot) {
                case 49 -> show(player, screen.npc, Math.max(0, m.page() - 1), null, 1);
                case 51 -> show(player, screen.npc, m.page() + 1, null, 1);
                case 53 -> player.closeInventory();
                default -> {
                    int row = slot / 9 - 1, column = slot % 9;
                    if (row < 0 || row >= CARD_ROWS || (column != 2 && column != 3 && column != 7 && column != 8)) return;
                    int entry = row * 2 + (column >= 5 ? 1 : 0);
                    Product product = m.cards().get(entry);
                    if (product == null) return;
                    if (product.offer().selling()) {
                        if (product.held() == 0) return;
                        trade(player, screen, product);
                    }
                    else show(player, screen.npc, m.page(), product.offer(), 1);
                }
            }
            return;
        }
        int change = switch (slot) {
            case 18 -> -10;
            case 19 -> -1;
            case 24 -> 1;
            case 25 -> 10;
            default -> 0;
        };
        if (change != 0) {
            int quantity = Math.max(1, Math.min(MAX_QUANTITY, m.quantity() + change));
            show(player, screen.npc, m.page(), m.selected().offer(), quantity);
        } else if (slot == 45) {
            show(player, screen.npc, m.page(), null, 1);
        } else if (slot == 52 || slot == 53) {
            trade(player, screen, m.selected());
        }
    }

    private void trade(Player player, Screen screen, Product product) {
        Model m = screen.model;
        Npc npc = npcs.get(screen.npc);
        if (npc == null || !npc.actions().contains(Action.SHOP) || catalog.forNpc(npc) != m.shop()
                || !closeEnough(player, npc) || player.getGameMode() == GameMode.SPECTATOR) {
            error(player, "상인 근처에서 이용해 주세요.");
            player.closeInventory();
            return;
        }
        Economy economy = economy();
        if (economy == null || economy.balance(player.getUniqueId()).isEmpty() || !ItemsAdder.areItemsLoaded()) {
            error(player, "아이템 또는 계좌를 아직 불러오지 못했습니다.");
            return;
        }
        Offer offer = product.offer();
        boolean selling = offer.selling();
        long unit = offer.price(selling);
        PlayerInventory inventory = player.getInventory();
        ItemStack[] original = ShopInventory.copy(inventory.getStorageContents());
        long held = selling ? ShopInventory.count(original, offer.item(), product.sample()) : m.quantity();
        if (selling && held == 0) {
            error(player, "판매할 아이템이 없습니다.");
            return;
        }
        if (!offer.enabled() || held < 1 || held > Integer.MAX_VALUE || (!selling && held > MAX_QUANTITY)
                || unit > Long.MAX_VALUE / held) {
            error(player, "이 수량으로 거래할 수 없습니다.");
            return;
        }
        int count = (int) held;
        long total = unit * count;
        ItemStack[] update = ShopInventory.copy(original);
        if (selling) {
            if (!ShopInventory.remove(update, offer.item(), product.sample(), count)) {
                error(player, "판매할 아이템이 부족합니다.");
                return;
            }
        } else {
            ItemStack fresh = ShopInventory.sample(offer);
            if (fresh == null || !ShopInventory.add(update, fresh, count, inventory.getMaxStackSize())) {
                error(player, "상품을 받으려면 인벤토리 공간이 필요합니다.");
                return;
            }
        }
        inventory.setStorageContents(update);
        Economy.Result result = selling ? economy.deposit(player.getUniqueId(), total) : economy.withdraw(player.getUniqueId(), total);
        if (result != Economy.Result.SUCCESS) {
            inventory.setStorageContents(original);
            error(player, result == Economy.Result.INSUFFICIENT_FUNDS ? "잔액이 부족합니다." : "거래를 저장하지 못했습니다.");
            return;
        }
        player.sendMessage(Component.text(selling ? "판매 완료. " : "구매 완료. ")
                .append(Component.text(offer.label() + " " + count + "개 "))
                .append(Component.text(ShopTitle.won(total), ShopTitle.GREEN)));
        show(player, screen.npc, m.page(), null, 1);
    }

    void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof Screen) player.closeInventory();
        }
    }

    private void error(Player player, String reason) {
        player.sendMessage(Component.text("[오류]", NamedTextColor.RED)
                .append(Component.text(" " + reason, NamedTextColor.WHITE)));
    }
}
