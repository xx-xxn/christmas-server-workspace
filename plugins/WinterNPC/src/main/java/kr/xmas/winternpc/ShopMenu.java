package kr.xmas.winternpc;

import dev.lone.itemsadder.api.ItemsAdder;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Consumer;
import kr.xmas.wintereconomy.api.Economy;
import kr.xmas.winternpc.NpcStore.Action;
import kr.xmas.winternpc.NpcStore.Npc;
import kr.xmas.winternpc.ShopCatalog.Offer;
import kr.xmas.winternpc.ShopCatalog.Shop;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.messaging.PluginMessageListener;

final class ShopMenu implements Listener, PluginMessageListener {
    static final String CHANNEL = "wintershop:screen_v3";
    private static final int CARD_WIDTH = 140;
    private static final int CARD_ROWS = 4;
    private static final int PAGE_SIZE = CARD_ROWS * 2;
    private static final int MAX_QUANTITY = 64;
    private final WinterNPC plugin;
    private final NpcStore npcs;
    private final ShopCatalog catalog;
    private final ShopMarket market;
    private final LandDeeds deeds;
    private final ShopLimits limits;

    private final Map<UUID, Screen> screens = new HashMap<>();

    private record Product(Offer offer, ItemStack sample, long held, long buy, long sell, ShopLimits.Stock stock) {
        long price(boolean selling) { return selling ? sell : buy; }

        long changedBase(boolean selling) {
            if (LandDeeds.ID.equals(offer.item())) return 0;
            long base = selling ? offer.sell() : offer.buy();
            return price(selling) > 0 && base != price(selling) ? base : 0;
        }
    }
    private record Screen(UUID player, UUID npc, Shop shop, int page, int quantity, long quote) {}
    private record ClientScreen(Screen screen, UUID token, List<Product> cards, Product selected, int lastPage) {}
    private final Map<UUID, Long> messageUntil = new HashMap<>();
    private final Map<UUID, ClientScreen> clientScreens = new HashMap<>();

    ShopMenu(WinterNPC plugin, NpcStore npcs, ShopCatalog catalog, ShopMarket market, LandDeeds deeds, ShopLimits limits) {
        this.plugin = plugin;
        this.npcs = npcs;
        this.catalog = catalog;
        this.market = market;
        this.deeds = deeds;
        this.limits = limits;
    }

    boolean open(Player player, Npc npc) {
        if (CosmeticShops.open(plugin, player, npc)) return true;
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
            close(player);
            error(player, "상인 근처에서 이용해 주세요.");
            return;
        }
        Shop shop = catalog.forNpc(npc);
        if (shop == null) shop = catalog.editable(npc);
        Economy economy = economy();
        OptionalLong balance = economy == null ? OptionalLong.empty() : economy.balance(player.getUniqueId());
        if (!ItemsAdder.areItemsLoaded() || balance.isEmpty()) {
            close(player);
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
            if (offer != null && offer.enabled() && (deeds != null || !LandDeeds.ID.equals(offer.item()))) {
                ItemStack sample = ShopInventory.sample(offer);
                if (sample != null) {
                    long held = ShopInventory.count(storage, offer.item(), sample);
                    boolean deed = LandDeeds.ID.equals(offer.item());
                    long sell = deed ? 0 : market.price(id, offer, true);
                    long buy = deed ? deeds.quote(player.getUniqueId(), 1) : market.price(id, offer, false);
                    if (buy > 0 || sell > 0) product = new Product(offer, sample, held, buy, sell, limits.stock(id, offer, player.getUniqueId()));
                }
            }
            cards.add(product);
            if (product != null && offer.buy() > 0 && offer.equals(selected)) chosen = product;
        }
        int maximum = chosen == null ? MAX_QUANTITY : chosen.stock().maximumOrder(MAX_QUANTITY);
        int displayQuantity = Math.clamp(quantity, 1, Math.max(1, maximum));
        long quote = chosen == null || maximum == 0 ? 0 : buyQuote(player, id, chosen.offer(), displayQuantity);
        Screen screen = new Screen(player.getUniqueId(), id, shop, current, displayQuantity, quote);
        if (player.getListeningPluginChannels().contains(CHANNEL)) {
            showClient(player, screen, npc.name(), cards, chosen, lastPage, balance.getAsLong());
            return;
        }
        clientScreens.remove(screen.player());
        List<DialogBody> body = new ArrayList<>();
        body.add(DialogBody.plainMessage(Component.text(market.countdown(id) + " · 열었을 때 기준")));
        body.add(DialogBody.plainMessage(Component.text("잔액 " + ShopTitle.won(balance.getAsLong()), ShopTitle.GREEN)));
        List<ActionButton> buttons = new ArrayList<>();
        if (chosen == null) {
            for (Product product : cards) {
                if (product == null) continue;
                if (product.buy() > 0) buttons.add(card(screen, product, false));
                if (product.sell() > 0) buttons.add(card(screen, product, true));
            }
            if (buttons.isEmpty()) body.add(DialogBody.plainMessage(Component.text("거래할 상품이 없습니다.")));
            if (lastPage > 0) {
                body.add(DialogBody.plainMessage(Component.text("페이지 " + (current + 1) + " / " + (lastPage + 1))));
                buttons.add(button("이전 페이지", screen, current > 0 ? p -> show(p, id, current - 1, null, 1) : null));
                buttons.add(button("다음 페이지", screen, current < lastPage ? p -> show(p, id, current + 1, null, 1) : null));
            }
            if (buttons.isEmpty()) buttons.add(button("닫기", screen, this::close));
        } else {
            Product product = chosen;
            body.add(DialogBody.item(product.sample()).build());
            body.add(DialogBody.plainMessage(Component.text(ShopTitle.name(product.offer(), product.sample()) + " · " + displayQuantity + "개")));
            if (maximum > 0) {
                body.add(DialogBody.plainMessage(Component.text("총액 " + (quote < 0 ? "금액 한도 초과" : ShopTitle.won(quote)), ShopTitle.GREEN)));
            }
            if (product.changedBase(false) > 0) {
                body.add(DialogBody.plainMessage(Component.text("개당 현재가 " + ShopTitle.won(product.buy())
                        + " · 기준가 " + ShopTitle.won(product.changedBase(false)))));
            }
            if (product.stock().limit() > 0) {
                body.add(DialogBody.plainMessage(Component.text(product.stock().label())));
            }
            for (int delta : new int[]{-10, -1, 10, 1}) {
                int next = Math.clamp(displayQuantity + delta, 1, Math.max(1, maximum));
                buttons.add(button((delta > 0 ? "+" : "") + delta + "개", screen,
                        next != displayQuantity ? p -> show(p, id, current, product.offer(), next) : null));
            }
            buttons.add(button("상품 목록", screen, p -> show(p, id, current, null, 1)));
            buttons.add(button("구매 확정", screen, quote > 0 && quote <= balance.getAsLong() ? p -> trade(p, screen, product, false) : null));
        }
        DialogBase base = DialogBase.builder(Component.text(npc.name()))
                .body(body).pause(false).afterAction(DialogBase.DialogAfterAction.NONE).build();
        DialogType type = DialogType.multiAction(buttons, button("닫기", screen, this::close), 2);
        Dialog dialog = Dialog.create(builder -> builder.empty().base(base).type(type));
        screens.put(screen.player(), screen);
        player.showDialog(dialog);
    }

    private void showClient(Player player, Screen screen, String title, List<Product> cards,
                            Product chosen, int lastPage, long balance) {
        List<Product> visible = cards.stream().filter(java.util.Objects::nonNull).toList();
        UUID token = UUID.randomUUID();
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeByte(1);
            out.writeLong(token.getMostSignificantBits());
            out.writeLong(token.getLeastSignificantBits());
            out.writeInt(screen.page());
            out.writeInt(lastPage + 1);
            out.writeLong(balance);
            out.writeUTF(shortText(title));
            out.writeInt(chosen == null ? 0 : chosen.offer().slot());
            out.writeByte(screen.quantity());
            out.writeLong(screen.quote());
            out.writeByte(visible.size());
            for (Product product : visible) {
                Offer offer = product.offer();
                out.writeInt(offer.slot());
                out.writeUTF(shortText(ShopTitle.name(offer, product.sample())));
                out.writeLong(product.buy());
                out.writeLong(product.sell());
                out.writeLong(product.held());
                byte[] stack = product.sample().serializeAsBytes();
                if (stack.length > 3000) stack = new ItemStack(product.sample().getType()).serializeAsBytes();
                out.writeShort(stack.length);
                out.write(stack);
            }
            // Older clients stop reading after the item stacks.
            for (Product product : visible) {
                out.writeLong(product.changedBase(false));
                out.writeLong(product.changedBase(true));
            }
            for (Product product : visible) {
                out.writeInt(product.stock().limit());
                out.writeInt(product.stock().remaining());
            }
        } catch (IOException | RuntimeException error) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "상점 화면 데이터를 만들지 못했습니다.", error);
            error(player, "상점 화면을 열지 못했습니다.");
            return;
        }
        screens.put(screen.player(), screen);
        clientScreens.put(screen.player(), new ClientScreen(screen, token, visible, chosen, lastPage));
        player.sendPluginMessage(plugin, CHANNEL, bytes.toByteArray());
    }

    private static String shortText(String value) {
        return value.length() <= 200 ? value : value.substring(0, 200);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel) || message.length != 21) return;
        ClientScreen view = clientScreens.get(player.getUniqueId());
        if (view == null) return;
        try (var in = new DataInputStream(new ByteArrayInputStream(message))) {
            UUID token = new UUID(in.readLong(), in.readLong());
            if (!view.token().equals(token)) return;
            int action = in.readUnsignedByte();
            int value = in.readInt();
            Screen screen = view.screen();
            if (action == 0) {
                clientScreens.remove(screen.player());
                screens.remove(screen.player());
                return;
            }
            Npc npc = npcs.get(screen.npc());
            if (npc == null || !closeEnough(player, npc) || catalog.forNpc(npc) != screen.shop()
                    || !npc.actions().contains(Action.SHOP) || player.getGameMode() == GameMode.SPECTATOR) {
                close(player);
                error(player, "상인 근처에서 이용해 주세요.");
                return;
            }
            Product selected = view.selected();
            if (action == 1 && selected == null && value >= 0 && value <= view.lastPage()) {
                show(player, screen.npc(), value, null, 1);
            } else if ((action == 2 || action == 6) && selected == null) {
                for (Product product : view.cards()) {
                    if (product.offer().slot() != value) continue;
                    if (action == 6 && product.sell() > 0) trade(player, screen, product, true);
                    else if (action == 2 && product.buy() > 0) show(player, screen.npc(), screen.page(), product.offer(), 1);
                    break;
                }
            } else if (action == 3 && selected != null && value >= 1 && value <= MAX_QUANTITY) {
                show(player, screen.npc(), screen.page(), selected.offer(), value);
            } else if (action == 4 && selected != null && value == selected.offer().slot()) {
                trade(player, screen, selected, false);
            } else if (action == 5 && selected != null) {
                show(player, screen.npc(), screen.page(), null, 1);
            }
        } catch (IOException ignored) {
            // Incomplete payloads do not change shop state.
        }
    }

    private ActionButton card(Screen screen, Product product, boolean selling) {
        Offer offer = product.offer();
        boolean available = selling ? product.held() > 0 : product.stock().maximumOrder(MAX_QUANTITY) > 0;
        String price = ShopTitle.won(product.price(selling));
        String name = ShopTitle.name(offer, product.sample());
        Component label = ShopTitle.card(name, product.sample().getType(), selling, available, price,
                plugin.getConfig().getBoolean("shop.card-resource-pack", true));
        Component tooltip = Component.text(name)
                .append(Component.newline()).append(Component.text("보유 " + product.held() + "개"))
                .append(Component.newline()).append(Component.text("개당 " + price))
                .hoverEvent(product.sample().asHoverEvent());
        long base = product.changedBase(selling);
        if (base > 0) {
            Component baseLine = Component.text("기준가 " + ShopTitle.won(base), NamedTextColor.GRAY);
            label = ShopTitle.card(name, product.sample().getType(), selling, available, price, false)
                    .append(Component.newline()).append(baseLine);
            tooltip = tooltip.append(Component.newline()).append(baseLine);
        }
        if (!selling && product.stock().limit() > 0) {
            Component stock = Component.text(product.stock().label(), NamedTextColor.GRAY);
            tooltip = tooltip.append(Component.newline()).append(stock);
            if (!available) label = Component.text(name + " · 구매 한도 도달", NamedTextColor.GRAY);
        }
        return ActionButton.create(label, tooltip, CARD_WIDTH, available ? action(screen, player -> {
            if (selling) trade(player, screen, product, true);
            else show(player, screen.npc(), screen.page(), offer, 1);
        }) : null);
    }

    private ActionButton button(String label, Screen screen, Consumer<Player> next) {
        return ActionButton.create(Component.text(label), null, CARD_WIDTH, next == null ? null : action(screen, next));
    }

    private DialogAction action(Screen screen, Consumer<Player> next) {
        return DialogAction.customClick((response, audience) -> {
            if (!(audience instanceof Player player) || !screen.player().equals(player.getUniqueId())) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && screens.get(screen.player()) == screen) next.accept(player);
            });
        }, ClickCallback.Options.builder().uses(ClickCallback.UNLIMITED_USES).build());
    }

    private int firstVisiblePage(Shop shop) {
        for (Offer offer : shop.offers().values()) {
            if (offer.enabled() && ShopInventory.sample(offer) != null) return (offer.slot() - 1) / PAGE_SIZE;
        }
        return 0;
    }

    private long buyQuote(Player player, UUID npc, Offer offer, int quantity) {
        if (LandDeeds.ID.equals(offer.item())) return deeds == null ? -1 : deeds.quote(player.getUniqueId(), quantity);
        long price = market.price(npc, offer, false);
        return price > Long.MAX_VALUE / quantity ? -1 : price * quantity;
    }

    private void trade(Player player, Screen screen, Product product, boolean selling) {
        Npc npc = npcs.get(screen.npc());
        if (npc == null || !npc.actions().contains(Action.SHOP) || catalog.forNpc(npc) != screen.shop()
                || !closeEnough(player, npc) || player.getGameMode() == GameMode.SPECTATOR) {
            error(player, "상인 근처에서 이용해 주세요.");
            close(player);
            return;
        }
        Economy economy = economy();
        if (economy == null || economy.balance(player.getUniqueId()).isEmpty() || !ItemsAdder.areItemsLoaded()) {
            error(player, "아이템 또는 계좌를 아직 불러오지 못했습니다.");
            return;
        }
        Offer offer = product.offer();
        boolean deed = LandDeeds.ID.equals(offer.item());
        if (deed && (deeds == null || selling)) return;
        ShopLimits.Stock stock = limits.stock(screen.npc(), offer, player.getUniqueId());
        if (!selling && screen.quantity() > stock.maximumOrder(MAX_QUANTITY)) {
            show(player, screen.npc(), screen.page(), offer, screen.quantity());
            error(player, stock.label());
            return;
        }
        long unit = deed ? deeds.quote(player.getUniqueId(), 1) : market.price(screen.npc(), offer, selling);
        if (unit <= 0) return;
        long currentQuote = selling ? 0 : buyQuote(player, screen.npc(), offer, screen.quantity());
        if (unit != product.price(selling) || (!selling && currentQuote != screen.quote())) {
            show(player, screen.npc(), screen.page(), selling ? null : offer, screen.quantity());
            error(player, "가격이 변동되었습니다. 새 가격을 확인해 주세요.");
            return;
        }
        PlayerInventory inventory = player.getInventory();
        ItemStack[] original = ShopInventory.copy(inventory.getStorageContents());
        long held = selling ? ShopInventory.count(original, offer.item(), product.sample()) : screen.quantity();
        if (selling && held == 0) {
            error(player, "판매할 아이템이 없습니다.");
            return;
        }
        if (!offer.enabled() || held < 1 || held > Integer.MAX_VALUE || (!selling && held > MAX_QUANTITY)
                || (selling ? unit > Long.MAX_VALUE / held : currentQuote <= 0)) {
            error(player, "이 수량으로 거래할 수 없습니다.");
            return;
        }
        int count = (int) held;
        long total = selling ? unit * count : currentQuote;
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
        Economy.Result result = selling ? economy.deposit(player.getUniqueId(), total) : economy.withdraw(player.getUniqueId(), total);
        if (result != Economy.Result.SUCCESS) {
            error(player, result == Economy.Result.INSUFFICIENT_FUNDS ? "잔액이 부족합니다." : "거래를 저장하지 못했습니다.");
            return;
        }
        boolean limited = !selling && stock.limit() > 0;
        boolean recorded = false;
        try {
            if (limited) {
                limits.record(screen.npc(), offer, player.getUniqueId(), count);
                recorded = true;
            }
            if (deed) deeds.change(player.getUniqueId(), count);
        } catch (IOException error) {
            if (recorded) {
                try { limits.record(screen.npc(), offer, player.getUniqueId(), -count); }
                catch (IOException rollback) { error.addSuppressed(rollback); }
            }
            Economy.Result refund = economy.deposit(player.getUniqueId(), total);
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "구매 기록 저장 실패. 환불 결과: " + refund, error);
            error(player, refund == Economy.Result.SUCCESS ? "구매 기록을 저장하지 못해 환불했습니다."
                    : "구매 기록과 자동 환불을 처리하지 못했습니다. 관리자에게 문의하세요.");
            return;
        }
        inventory.setStorageContents(update);
        if (selling) market.record(screen.npc(), offer.slot(), count, total);
        player.sendMessage(Component.text(selling ? "판매 완료. " : "구매 완료. ")
                .append(Component.text(ShopTitle.name(offer, product.sample()) + " " + count + "개 "))
                .append(Component.text(ShopTitle.won(total), ShopTitle.GREEN)));
        show(player, screen.npc(), screen.page(), null, 1);
    }

    void tickMarketStatus() {
        for (var entry : clientScreens.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || System.nanoTime() < messageUntil.getOrDefault(entry.getKey(), 0L)) continue;
            sendStatus(player, market.countdown(entry.getValue().screen().npc()));
        }
    }

    private void sendStatus(Player player, String text) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeByte(2);
            out.writeUTF(text);
            player.sendPluginMessage(plugin, CHANNEL, bytes.toByteArray());
        } catch (IOException error) {
            plugin.getLogger().log(java.util.logging.Level.FINE, "상점 시세 시간을 보내지 못했습니다.", error);
        }
    }

    private void close(Player player) {
        messageUntil.remove(player.getUniqueId());
        screens.remove(player.getUniqueId());
        if (clientScreens.remove(player.getUniqueId()) != null) {
            player.sendPluginMessage(plugin, CHANNEL, new byte[]{0});
        } else {
            player.closeDialog();
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        messageUntil.remove(event.getPlayer().getUniqueId());
        screens.remove(event.getPlayer().getUniqueId());
        clientScreens.remove(event.getPlayer().getUniqueId());
    }

    void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (screens.containsKey(player.getUniqueId())) close(player);
        }
    }

    private void error(Player player, String reason) {
        messageUntil.put(player.getUniqueId(), System.nanoTime() + 5_000_000_000L);
        if (clientScreens.containsKey(player.getUniqueId())) {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeByte(2);
                out.writeUTF(reason);
                player.sendPluginMessage(plugin, CHANNEL, bytes.toByteArray());
            } catch (IOException exception) {
                plugin.getLogger().log(java.util.logging.Level.FINE, "상점 오류 메시지를 만들지 못했습니다.", exception);
            }
        }
        player.sendMessage(Component.text("[오류]", NamedTextColor.RED)
                .append(Component.text(" " + reason, NamedTextColor.WHITE)));
    }
}
