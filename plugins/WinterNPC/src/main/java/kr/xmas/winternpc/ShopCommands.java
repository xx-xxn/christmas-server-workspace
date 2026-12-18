package kr.xmas.winternpc;

import dev.lone.itemsadder.api.CustomStack;
import dev.lone.itemsadder.api.ItemsAdder;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import kr.xmas.winternpc.ShopCatalog.Offer;
import kr.xmas.winternpc.ShopCatalog.Shop;
import kr.xmas.winternpc.NpcStore.Npc;
import kr.xmas.winternpc.NpcStore.Action;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;

final class ShopCommands implements BasicCommand {
    private final WinterNPC plugin;
    private final ShopCatalog catalog;
    private final ShopMarket market;
    private final LandDeeds deeds;
    private final ShopLimits limits;
    private final NpcStore npcs;
    private final Map<UUID, UUID> selections = new HashMap<>();

    ShopCommands(WinterNPC plugin, NpcStore npcs, ShopCatalog catalog, ShopMarket market, LandDeeds deeds, ShopLimits limits) {
        this.plugin = plugin;
        this.npcs = npcs;
        this.catalog = catalog;
        this.market = market;
        this.deeds = deeds;
        this.limits = limits;
    }

    @Override public String permission() { return "winternpc.admin"; }

    @Override public void execute(CommandSourceStack source, String[] args) {
        var sender = source.getSender();
        if (!sender.hasPermission(permission())) return;
        if (!(sender instanceof Player player)) {
            sender.sendMessage("상점 관리 명령은 게임에서 실행해 주세요.");
            return;
        }
        if (args.length == 0) {
            player.sendMessage("/상점 선택 <NPC 이름> | /상점 등록 | /상점 수정 <아이템 ID 또는 이름> <구매|판매> <금액> | /상점 제거 <아이템 ID 또는 이름> | /상점 제한 <아이템> <수량|해제>");
            return;
        }
        try {
            switch (args[0]) {
                case "선택" -> {
                    String name = String.join(" ", List.of(args).subList(1, args.length));
                    Npc npc = npcs.find(name);
                    if (npc == null || !npc.actions().contains(Action.SHOP)) {
                        throw new IllegalArgumentException("상점 기능을 가진 NPC 이름을 입력하세요.");
                    }
                    selections.put(player.getUniqueId(), npc.id());
                    player.sendMessage(npc.name() + " 상점을 선택했습니다.");
                }
                case "등록" -> register(player, args, selected(player));
                case "수정" -> price(player, args, selected(player));
                case "제한" -> limit(player, args, selected(player));
                case "제거" -> remove(player, args, selected(player));
                case "변동" -> {
                    if (args.length == 2 && (args[1].equals("켜기") || args[1].equals("끄기"))) {
                        Npc npc = selectedNpc(player);
                        market.setEnabled(npc.id(), args[1].equals("켜기"));
                        player.sendMessage(npc.name() + " · " + market.countdown(npc.id()));
                        return;
                    }
                    if (args.length == 3) market.configure(args[1], args[2]);
                    else if (args.length != 1) throw new IllegalArgumentException("/상점 변동 <간격|기준|변동폭|한도> <값>");
                    player.sendMessage(market.settings());
                }
                default -> player.sendMessage("/상점 명령으로 사용법을 확인하세요.");
            }
        } catch (IllegalArgumentException error) {
            player.sendMessage("[오류] " + error.getMessage());
        } catch (IOException error) {
            plugin.getLogger().log(Level.WARNING, "상점 설정을 저장하지 못했습니다.", error);
            player.sendMessage("[오류] 상점 설정을 저장하지 못했습니다. 변경이 적용되지 않았습니다.");
        }
    }

    private Shop selected(Player player) {
        Npc npc = selectedNpc(player);
        if (npc == null) throw new IllegalArgumentException("/상점 선택 <NPC 이름>을 먼저 실행하세요.");
        return catalog.editable(npc);
    }

    private Npc selectedNpc(Player player) {
        UUID id = selections.get(player.getUniqueId());
        Npc npc = id == null ? null : npcs.get(id);
        if (id == null) {
            List<Npc> vendors = vendors();
            if (vendors.size() == 1) npc = vendors.getFirst();
        }
        return npc != null && npc.actions().contains(Action.SHOP) ? npc : null;
    }

    private List<Npc> vendors() {
        return npcs.all().stream().filter(npc -> npc.actions().contains(Action.SHOP)).toList();
    }

    private void register(Player player, String[] args, Shop shop) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("주 손에 아이템을 들고 /상점 등록을 실행하세요.");
        var stack = player.getInventory().getItemInMainHand();
        if (stack.isEmpty()) throw new IllegalArgumentException("등록할 아이템을 주 손에 들어 주세요.");
        if (!ItemsAdder.areItemsLoaded()) throw new IllegalArgumentException("아이템을 불러오는 중입니다.");
        CustomStack custom = CustomStack.byItemStack(stack);
        var meta = stack.getItemMeta();
        var display = meta == null ? null : meta.displayName();
        String label = display == null ? ShopTitle.itemName(stack)
                : PlainTextComponentSerializer.plainText().serialize(display);
        String id = custom == null ? null : custom.getNamespacedID();
        boolean deed = LandDeeds.ID.equals(id);
        if (deed && deeds == null) throw new IllegalArgumentException("집문서 등록에는 WorldGuard가 필요합니다.");
        int slot = catalog.register(shop, id, stack, label, deed ? deeds.initialPrice() : 0);
        player.sendMessage(shop.title() + " " + slot + "번 슬롯에 " + label + " 등록 완료.");
        if (deed) {
            player.sendMessage("개인별 집문서 가격이 자동 적용됩니다. 기준가는 WinterNPC config.yml에서 설정하세요.");
            return;
        }
        player.sendMessage("/상점 수정 " + (custom == null ? stack.getType().getKey().asString() : custom.getNamespacedID())
                + " <구매|판매> <금액>으로 가격을 설정하세요.");
    }

    private void price(Player player, String[] args, Shop shop) throws IOException {
        if (args.length < 4) {
            throw new IllegalArgumentException("/상점 수정 <아이템 ID 또는 이름> <구매|판매> <금액>");
        }
        int firstPrice = 2;
        while (firstPrice < args.length && !isDirection(args[firstPrice])) firstPrice++;
        if (firstPrice == args.length || (args.length - firstPrice) % 2 != 0) {
            throw new IllegalArgumentException("구매 또는 판매와 금액을 한 쌍 이상 입력하세요.");
        }
        Offer offer = findOffer(shop, String.join(" ", List.of(args).subList(1, firstPrice)));
        if (LandDeeds.ID.equals(offer.item())) {
            throw new IllegalArgumentException("집문서 가격은 WinterNPC config.yml에서 설정하세요.");
        }
        long buy = offer.buy();
        long sell = offer.sell();
        boolean buySet = false;
        boolean sellSet = false;
        for (int index = firstPrice; index < args.length; index += 2) {
            String mode = args[index];
            if (!isDirection(mode)) throw new IllegalArgumentException("구매 또는 판매를 입력하세요.");
            long value;
            try { value = Long.parseLong(args[index + 1]); }
            catch (NumberFormatException error) { throw new IllegalArgumentException("가격은 원 단위의 숫자로 입력하세요."); }
            if (value < 0) throw new IllegalArgumentException("가격은 0원 이상이어야 합니다.");
            if (mode.equals("구매") && !buySet) {
                buy = value;
                buySet = true;
            } else if (mode.equals("판매") && !sellSet) {
                sell = value;
                sellSet = true;
            } else {
                throw new IllegalArgumentException("구매와 판매는 각각 한 번만 입력하세요.");
            }
        }
        catalog.update(shop, offer.priced(buy, sell));
        player.sendMessage(shop.title() + " " + offer.slot() + "번 " + ShopTitle.name(offer)
                + " · 기준 구매가 " + priceLabel(buy) + " · 기준 판매가 " + priceLabel(sell));
    }

    private static boolean isDirection(String value) { return value.equals("구매") || value.equals("판매"); }

    private static String priceLabel(long amount) { return amount == 0 ? "꺼짐" : ShopTitle.won(amount); }

    private void remove(Player player, String[] args, Shop shop) throws IOException {
        if (args.length < 2 || args[1].isBlank()) {
            throw new IllegalArgumentException("/상점 제거 <아이템 ID 또는 이름>");
        }
        String input = String.join(" ", List.of(args).subList(1, args.length));
        Offer offer = findOffer(shop, input);
        String label = ShopTitle.name(offer);
        catalog.remove(shop, offer);
        market.forget(selectedNpc(player).id(), offer.slot());
        try { market.save(); }
        catch (IOException error) { plugin.getLogger().log(Level.WARNING, "상점 가격 기록을 저장하지 못했습니다.", error); }
        player.sendMessage(shop.title() + " " + offer.slot() + "번 슬롯에서 " + label + " 제거 완료.");
    }

    private void limit(Player player, String[] args, Shop shop) throws IOException {
        if (args.length < 3) throw new IllegalArgumentException("/상점 제한 <아이템 ID 또는 이름> <수량|해제>");
        Offer offer = findOffer(shop, String.join(" ", List.of(args).subList(1, args.length - 1)));
        String value = args[args.length - 1];
        int limit = 0;
        if (!value.equals("해제")) {
            try { limit = Integer.parseInt(value); }
            catch (NumberFormatException error) { throw new IllegalArgumentException("구매 한도는 1 이상의 정수로 입력하세요."); }
            if (limit < 1) throw new IllegalArgumentException("구매 한도는 1 이상의 정수로 입력하세요.");
            if (offer.buy() <= 0) throw new IllegalArgumentException("상품의 구매가를 먼저 설정하세요.");
        }
        limits.set(selectedNpc(player).id(), offer, limit);
        player.sendMessage(offer.label() + " · " + (limit == 0 ? "구매 한도 해제" : "플레이어당 누적 " + limit + "개"));
    }

    private Offer findOffer(Shop shop, String input) {
        String name = NpcStore.key(input);
        List<Offer> matches = shop.offers().values().stream()
                .filter(offer -> name.equals(offer.lookupId()) || name.equals("#" + offer.slot())).toList();
        if (matches.isEmpty()) {
            matches = shop.offers().values().stream()
                    .filter(offer -> NpcStore.key(offer.label()).equals(name)
                            || NpcStore.key(ShopTitle.name(offer)).equals(name)).toList();
        }
        if (matches.isEmpty()) throw new IllegalArgumentException("등록된 아이템을 찾을 수 없습니다.");
        if (matches.size() > 1) {
            String slots = String.join(", ", matches.stream().map(offer -> "#" + offer.slot()).toList());
            throw new IllegalArgumentException("상품이 여럿입니다. 고유한 아이템 ID 또는 슬롯 번호(" + slots + ")를 입력하세요.");
        }
        return matches.getFirst();
    }

    @Override public Collection<String> suggest(CommandSourceStack source, String[] args) {
        if (!source.getSender().hasPermission(permission())) return List.of();
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0];
            return List.of("선택", "등록", "수정", "제거", "변동", "제한").stream().filter(word -> word.startsWith(prefix)).toList();
        }
        if (args[0].equals("선택") && args.length == 2) {
            return vendors().stream().map(Npc::name).filter(name -> name.startsWith(args[1])).toList();
        }
        if (args.length == 2 && (args[0].equals("제거") || args[0].equals("수정") || args[0].equals("제한"))
                && source.getSender() instanceof Player player) {
            Npc npc = selectedNpc(player);
            Shop shop = npc == null ? null : catalog.forNpc(npc);
            if (shop == null) return List.of();
            String prefix = NpcStore.key(args[1]);
            return shop.offers().values().stream().map(Offer::lookupId).distinct()
                    .filter(id -> id.startsWith(prefix) || (prefix.indexOf(':') < 0
                            && id.substring(id.indexOf(':') + 1).startsWith(prefix))).toList();
        }
        if (args.length == 2 && args[0].equals("변동")) {
            return List.of("켜기", "끄기", "간격", "기준", "변동폭", "한도").stream().filter(option -> option.startsWith(args[1])).toList();
        }
        if (args.length == 3 && args[0].equals("변동") && args[1].equals("기준")) {
            return List.of("판매량", "판매총액").stream().filter(option -> option.startsWith(args[2])).toList();
        }
        if (args.length == 5 && args[0].equals("수정") && isDirection(args[2])) {
            return List.of(args[2].equals("구매") ? "판매" : "구매").stream().filter(mode -> mode.startsWith(args[4])).toList();
        }
        if (args.length == 3 && args[0].equals("수정")) {
            return List.of("구매", "판매").stream().filter(mode -> mode.startsWith(args[2])).toList();
        }
        return List.of();
    }
}
