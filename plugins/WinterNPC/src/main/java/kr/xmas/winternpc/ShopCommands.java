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
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;

final class ShopCommands implements BasicCommand {
    private final WinterNPC plugin;
    private final ShopCatalog catalog;
    private final Map<UUID, String> selections = new HashMap<>();

    ShopCommands(WinterNPC plugin, ShopCatalog catalog) {
        this.plugin = plugin;
        this.catalog = catalog;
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
            player.sendMessage("/상점 선택 <상점 이름> | /상점 등록 | /상점 수정 <슬롯> 가격 구매 <금액> 판매 <금액>");
            return;
        }
        try {
            switch (args[0]) {
                case "선택" -> {
                    String name = String.join(" ", List.of(args).subList(1, args.length));
                    Shop shop = catalog.get(name);
                    if (shop == null) throw new IllegalArgumentException("등록된 상점: " + String.join(", ", catalog.names()));
                    selections.put(player.getUniqueId(), shop.id());
                    player.sendMessage(shop.title() + " 상점을 선택했습니다.");
                }
                case "등록" -> register(player, args, selected(player));
                case "수정" -> price(player, args, selected(player));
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
        String name = selections.get(player.getUniqueId());
        if (name == null && catalog.names().size() == 1) name = catalog.names().getFirst();
        Shop shop = catalog.get(name);
        if (shop == null) throw new IllegalArgumentException("/상점 선택 <상점 이름>을 먼저 실행하세요.");
        return shop;
    }

    private void register(Player player, String[] args, Shop shop) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("주 손에 아이템을 들고 /상점 등록을 실행하세요.");
        var stack = player.getInventory().getItemInMainHand();
        if (stack.isEmpty()) throw new IllegalArgumentException("등록할 아이템을 주 손에 들어 주세요.");
        if (!ItemsAdder.areItemsLoaded()) throw new IllegalArgumentException("아이템을 불러오는 중입니다.");
        CustomStack custom = CustomStack.byItemStack(stack);
        var meta = stack.getItemMeta();
        var display = meta == null ? null : meta.displayName();
        String label = display == null ? stack.getType().name()
                : PlainTextComponentSerializer.plainText().serialize(display);
        int slot = catalog.register(shop, custom == null ? null : custom.getNamespacedID(), stack, label);
        player.sendMessage(shop.title() + " " + slot + "번 슬롯에 " + label + " 등록 완료.");
        player.sendMessage("/상점 수정 " + slot + " 가격 구매 <금액> 또는 판매 <금액>으로 가격을 설정하세요.");
    }

    private void price(Player player, String[] args, Shop shop) throws IOException {
        if ((args.length != 5 && args.length != 7) || !args[2].equals("가격")) {
            throw new IllegalArgumentException("/상점 수정 <슬롯> 가격 구매 <금액> 판매 <금액>");
        }
        int slot;
        try {
            slot = Integer.parseInt(args[1]);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("슬롯 번호는 1 이상의 숫자여야 합니다.");
        }
        Offer offer = shop.offers().get(slot);
        if (offer == null) throw new IllegalArgumentException("해당 슬롯에 등록된 상품이 없습니다.");
        long buy = offer.buy(), sell = offer.sell();
        boolean buySet = false, sellSet = false;
        for (int index = 3; index < args.length; index += 2) {
            long value;
            try {
                value = Long.parseLong(args[index + 1]);
            } catch (NumberFormatException error) {
                throw new IllegalArgumentException("가격은 원 단위의 숫자로 입력하세요.");
            }
            if (value < 0) throw new IllegalArgumentException("가격은 0원 이상이어야 합니다.");
            switch (args[index]) {
                case "구매" -> {
                    if (buySet) throw new IllegalArgumentException("구매 가격이 중복되었습니다.");
                    buySet = true;
                    buy = value;
                }
                case "판매" -> {
                    if (sellSet) throw new IllegalArgumentException("판매 가격이 중복되었습니다.");
                    sellSet = true;
                    sell = value;
                }
                default -> throw new IllegalArgumentException("구매 또는 판매를 입력하세요.");
            }
        }
        catalog.update(shop, offer.priced(buy, sell));
        player.sendMessage(shop.title() + " " + slot + "번 슬롯 가격 저장. 구매 "
                + (buy == 0 ? "꺼짐" : ShopTitle.won(buy)) + " · 판매 " + (sell == 0 ? "꺼짐" : ShopTitle.won(sell)));
    }

    @Override public Collection<String> suggest(CommandSourceStack source, String[] args) {
        if (!source.getSender().hasPermission(permission())) return List.of();
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0];
            return List.of("선택", "등록", "수정").stream().filter(word -> word.startsWith(prefix)).toList();
        }
        if (args[0].equals("선택") && args.length == 2) {
            return catalog.names().stream().filter(name -> name.startsWith(args[1])).toList();
        }
        return List.of();
    }
}
