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
    private final NpcStore npcs;
    private final Map<UUID, UUID> selections = new HashMap<>();

    ShopCommands(WinterNPC plugin, NpcStore npcs, ShopCatalog catalog) {
        this.plugin = plugin;
        this.npcs = npcs;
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
            player.sendMessage("/상점 선택 <NPC 이름> | /상점 등록 | /상점 수정 <아이템 ID 또는 이름> <구매|판매> <금액>");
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
        UUID id = selections.get(player.getUniqueId());
        Npc npc = id == null ? null : npcs.get(id);
        if (id == null) {
            List<Npc> vendors = vendors();
            if (vendors.size() == 1) npc = vendors.getFirst();
        }
        if (npc == null || !npc.actions().contains(Action.SHOP)) {
            throw new IllegalArgumentException("/상점 선택 <NPC 이름>을 먼저 실행하세요.");
        }
        return catalog.editable(npc);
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
        String label = display == null ? materialLabel(stack.getType())
                : PlainTextComponentSerializer.plainText().serialize(display);
        int slot = catalog.register(shop, custom == null ? null : custom.getNamespacedID(), stack, label);
        player.sendMessage(shop.title() + " " + slot + "번 슬롯에 " + label + " 등록 완료.");
        player.sendMessage("/상점 수정 " + (custom == null ? stack.getType().getKey().asString() : custom.getNamespacedID())
                + " <구매|판매> <금액>으로 가격을 설정하세요.");
    }

    private void price(Player player, String[] args, Shop shop) throws IOException {
        if (args.length < 4) {
            throw new IllegalArgumentException("/상점 수정 <아이템 ID 또는 이름> <구매|판매> <금액>");
        }
        String name = NpcStore.key(String.join(" ", List.of(args).subList(1, args.length - 2)));
        List<Offer> matches = shop.offers().values().stream().filter(offer -> offer.lookupId().equalsIgnoreCase(name)).toList();
        if (matches.isEmpty()) {
            matches = shop.offers().values().stream().filter(offer -> NpcStore.key(offer.label()).equals(name)).toList();
        }
        if (matches.isEmpty()) throw new IllegalArgumentException("등록된 아이템을 찾을 수 없습니다.");
        if (matches.size() > 1) throw new IllegalArgumentException("상품이 여럿입니다. 고유한 아이템 ID 또는 표시 이름을 입력하세요.");
        String mode = args[args.length - 2];
        if (!mode.equals("구매") && !mode.equals("판매")) throw new IllegalArgumentException("구매 또는 판매를 입력하세요.");
        long value;
        try {
            value = Long.parseLong(args[args.length - 1]);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("가격은 원 단위의 숫자로 입력하세요.");
        }
        if (value < 0) throw new IllegalArgumentException("가격은 0원 이상이어야 합니다.");
        Offer offer = matches.getFirst();
        if (value == 0 && offer.price(mode.equals("판매")) == 0) {
            player.sendMessage("이 상품의 " + mode + "가 이미 꺼져 있습니다.");
            return;
        }
        boolean purchase = mode.equals("구매");
        long buy = purchase ? value : value == 0 ? offer.buy() : 0;
        long sell = purchase ? value == 0 ? offer.sell() : 0 : value;
        catalog.update(shop, offer.priced(buy, sell));
        player.sendMessage(shop.title() + " " + offer.slot() + "번 " + offer.label() + " · " + mode + " "
                + (value == 0 ? "꺼짐" : ShopTitle.won(value)));
    }

    private String materialLabel(org.bukkit.Material material) {
        return switch (material) {
            case IRON_INGOT -> "철괴";
            case GOLD_INGOT -> "금괴";
            case COPPER_INGOT -> "구리 주괴";
            case NETHERITE_INGOT -> "네더라이트 주괴";
            case DIAMOND -> "다이아몬드";
            case EMERALD -> "에메랄드";
            case COAL -> "석탄";
            case LAPIS_LAZULI -> "청금석";
            case REDSTONE -> "레드스톤 가루";
            case RAW_IRON -> "철 원석";
            case RAW_GOLD -> "금 원석";
            case RAW_COPPER -> "구리 원석";
            default -> material.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        };
    }

    @Override public Collection<String> suggest(CommandSourceStack source, String[] args) {
        if (!source.getSender().hasPermission(permission())) return List.of();
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0];
            return List.of("선택", "등록", "수정").stream().filter(word -> word.startsWith(prefix)).toList();
        }
        if (args[0].equals("선택") && args.length == 2) {
            return vendors().stream().map(Npc::name).filter(name -> name.startsWith(args[1])).toList();
        }
        return List.of();
    }
}
