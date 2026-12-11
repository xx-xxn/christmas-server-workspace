package kr.xmas.winternpc;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;
import kr.xmas.winternpc.ShopCatalog.Offer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

final class ShopTitle {
    static final TextColor GREEN = TextColor.color(0x65ed95);
    private static final Key CARD_FONT = Key.key("wintershop", "card");
    private static final Properties KOREAN_NAMES = loadNames();

    private ShopTitle() {}

    private static Properties loadNames() {
        Properties names = new Properties();
        try (var bytes = ShopTitle.class.getResourceAsStream("/ko-item-names.properties")) {
            if (bytes == null) throw new IllegalStateException("Missing Korean item names");
            try (var reader = new InputStreamReader(bytes, StandardCharsets.UTF_8)) {
                names.load(reader);
            }
        } catch (IOException error) {
            throw new UncheckedIOException("Could not load Korean item names", error);
        }
        return names;
    }

    static String won(long amount) { return String.format(Locale.KOREA, "%,d원", amount); }

    static String itemName(ItemStack stack) {
        Material material = stack.getType();
        String key = material.getKey().getKey();
        String fallback = key.replace('_', ' ');
        return KOREAN_NAMES.getProperty(stack.translationKey(),
                KOREAN_NAMES.getProperty("item.minecraft." + key,
                        KOREAN_NAMES.getProperty("block.minecraft." + key, fallback)));
    }

    static String name(Offer offer, ItemStack stack) {
        String label = offer.label();
        String originalDefault = stack.getType().name().replace('_', ' ');
        return offer.item() == null && label.equalsIgnoreCase(originalDefault)
                ? itemName(stack) : label;
    }

    static String name(Offer offer) {
        return offer.item() == null ? name(offer, offer.storedStack()) : offer.label();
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
