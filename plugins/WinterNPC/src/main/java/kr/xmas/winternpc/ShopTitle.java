package kr.xmas.winternpc;

import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;

final class ShopTitle {
    static final TextColor GREEN = TextColor.color(0x65ed95);
    private static final Key CARD_FONT = Key.key("wintershop", "card");
    private static final Map<Material, String> MINERAL_NAMES = Map.ofEntries(
            Map.entry(Material.COAL_BLOCK, "석탄 블록"),
            Map.entry(Material.IRON_BLOCK, "철 블록"),
            Map.entry(Material.GOLD_BLOCK, "금 블록"),
            Map.entry(Material.COPPER_BLOCK, "구리 블록"),
            Map.entry(Material.EXPOSED_COPPER, "약간 녹슨 구리"),
            Map.entry(Material.WEATHERED_COPPER, "녹슨 구리"),
            Map.entry(Material.OXIDIZED_COPPER, "산화된 구리"),
            Map.entry(Material.REDSTONE_BLOCK, "레드스톤 블록"),
            Map.entry(Material.LAPIS_BLOCK, "청금석 블록"),
            Map.entry(Material.EMERALD_BLOCK, "에메랄드 블록"),
            Map.entry(Material.DIAMOND_BLOCK, "다이아몬드 블록"),
            Map.entry(Material.NETHERITE_BLOCK, "네더라이트 블록"));

    private ShopTitle() {}

    static String won(long amount) { return String.format(Locale.KOREA, "%,d원", amount); }

    static String name(String label, Material material) {
        String vanillaLabel = material.name().replace('_', ' ');
        return label.equalsIgnoreCase(vanillaLabel) ? MINERAL_NAMES.getOrDefault(material, label) : label;
    }

    static Component card(String name, Material material, boolean selling, boolean available, String price, boolean decorated) {
        String trade = (selling ? " 판매 " : " 구매 ") + price;
        TextColor color = available ? (selling ? NamedTextColor.RED : GREEN) : NamedTextColor.GRAY;
        if (!decorated) return Component.text(name).append(Component.text(trade, color));
        if (width(trade) > 78) trade = selling ? " 판매" : " 구매";
        String shown = fit(name, 106 - width(trade));
        int labelWidth = width(shown) + width(trade);
        int icon = switch (material) {
            case COAL_BLOCK -> 1;
            case IRON_BLOCK -> 2;
            case GOLD_BLOCK -> 3;
            case COPPER_BLOCK -> 4;
            case EXPOSED_COPPER, WEATHERED_COPPER, OXIDIZED_COPPER -> 5;
            case REDSTONE_BLOCK -> 6;
            case LAPIS_BLOCK -> 7;
            case EMERALD_BLOCK -> 8;
            case DIAMOND_BLOCK -> 9;
            case NETHERITE_BLOCK -> 10;
            default -> 0;
        };
        char art = (char) (0xe100 + icon * 3 + (available ? (selling ? 1 : 0) : 2));
        return Component.text(String.valueOf(art), NamedTextColor.WHITE).font(CARD_FONT)
                .shadowColor(ShadowColor.none())
                .append(space(22 - 131))
                .append(Component.text(shown, NamedTextColor.WHITE).font(Key.key("minecraft", "default")))
                .append(Component.text(trade, color).font(Key.key("minecraft", "default")))
                .append(space(109 - labelWidth));
    }

    private static Component space(int pixels) {
        return Component.text(String.valueOf((char) (0xe380 + pixels))).font(CARD_FONT);
    }

    private static String fit(String label, int limit) {
        if (width(label) <= limit) return label;
        StringBuilder result = new StringBuilder();
        int remaining = limit - 8;
        for (int codePoint : label.codePoints().toArray()) {
            int step = glyphWidth(codePoint);
            if (step > remaining) break;
            result.appendCodePoint(codePoint);
            remaining -= step;
        }
        return result.append('…').toString();
    }

    private static int width(String text) {
        return text.codePoints().map(ShopTitle::glyphWidth).sum();
    }

    private static int glyphWidth(int codePoint) {
        if (codePoint == ' ') return 4;
        if (",.:!|i".indexOf(codePoint) >= 0) return 2;
        if (codePoint == 'l') return 3;
        return codePoint < 127 ? 6 : 8;
    }
}
