package kr.xmas.winternpc;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class ShopCatalog {
    record Offer(String item, String label, String grade, long buy, long sell) {
        long price(boolean selling) { return selling ? sell : buy; }
    }
    record Shop(String title, List<Offer> offers) {}
    private static final Pattern ITEM_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private final Map<String, Shop> shops = new LinkedHashMap<>();
    private final boolean overlay;

    ShopCatalog(File file) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file);
        overlay = yaml.getBoolean("overlay", true);
        ConfigurationSection entries = yaml.getConfigurationSection("shops");
        if (entries == null) throw new InvalidConfigurationException("상점 목록이 없습니다.");
        for (String id : entries.getKeys(false)) {
            ConfigurationSection section = entries.getConfigurationSection(id);
            if (section == null) throw new InvalidConfigurationException("잘못된 상점 항목 " + id);
            List<Offer> offers = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (Map<?, ?> row : section.getMapList("offers")) {
                if (!(row.get("item") instanceof String item) || !ITEM_ID.matcher(item).matches() || !seen.add(item)) {
                    throw new InvalidConfigurationException("잘못되었거나 중복된 상품 ID " + row.get("item"));
                }
                long buy = price(row.get("buy"));
                long sell = price(row.get("sell"));
                if (buy == 0 && sell == 0) throw new InvalidConfigurationException("거래 가격 누락 " + item);
                String label = row.get("label") instanceof String text ? text : item;
                String grade = row.get("grade") instanceof String text ? text : "";
                offers.add(new Offer(item, label, grade, buy, sell));
            }
            shops.put(NpcStore.key(id), new Shop(section.getString("title", id), List.copyOf(offers)));
        }
    }

    private long price(Object value) throws InvalidConfigurationException {
        if (value == null) return 0;
        if (!(value instanceof Integer || value instanceof Long) || ((Number) value).longValue() <= 0) {
            throw new InvalidConfigurationException("가격은 1원 이상이어야 합니다.");
        }
        return ((Number) value).longValue();
    }

    Shop get(String name) { return name == null ? null : shops.get(NpcStore.key(name)); }
    boolean overlay() { return overlay; }
}
