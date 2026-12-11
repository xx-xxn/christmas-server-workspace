package kr.xmas.winternpc;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import kr.xmas.winternpc.NpcStore.Npc;

final class ShopCatalog {
    record Offer(int slot, String item, String template, String label, String grade, long buy, long sell) {
        long price(boolean selling) { return selling ? sell : buy; }
        boolean enabled() { return buy > 0 || sell > 0; }
        boolean selling() { return sell > 0; }

        String lookupId() {
            return item != null ? item : storedStack().getType().getKey().asString();
        }

        Offer priced(long buy, long sell) {
            return new Offer(slot, item, template, label, grade, buy, sell);
        }

        ItemStack storedStack() { return ItemStack.deserializeBytes(Base64.getDecoder().decode(template)); }
    }

    record Shop(String id, String title, NavigableMap<Integer, Offer> offers) {}

    private static final Pattern ITEM_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private final Map<String, Shop> shops = new LinkedHashMap<>();
    private final Path file;

    ShopCatalog(File file) throws IOException, InvalidConfigurationException {
        this.file = file.toPath();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file);
        ConfigurationSection entries = yaml.getConfigurationSection("shops");
        if (entries == null) throw new InvalidConfigurationException("상점 목록이 없습니다.");
        for (String id : entries.getKeys(false)) {
            ConfigurationSection section = entries.getConfigurationSection(id);
            if (section == null) throw new InvalidConfigurationException("잘못된 상점 항목 " + id);
            NavigableMap<Integer, Offer> offers = new TreeMap<>();
            Set<String> seen = new HashSet<>();
            for (Map<?, ?> row : section.getMapList("offers")) {
                String item = row.get("item") instanceof String value ? value : null;
                String template = row.get("template") instanceof String value ? value : null;
                if ((item == null) == (template == null) || (item != null && (!ITEM_ID.matcher(item).matches() || !seen.add(item)))) {
                    throw new InvalidConfigurationException("잘못되었거나 중복된 상품 " + row.get("item"));
                }
                int slot = slot(row.get("slot"), offers);
                long buy = price(row.get("buy"));
                long sell = price(row.get("sell"));
                String label = row.get("label") instanceof String value ? value : item == null ? "상품" : item;
                String grade = row.get("grade") instanceof String value ? value : "";
                Offer offer = new Offer(slot, item, template, label, grade, buy, sell);
                if (template != null) {
                    try {
                        if (offer.storedStack().isEmpty()) throw new IllegalArgumentException("빈 아이템");
                    } catch (RuntimeException error) {
                        throw new InvalidConfigurationException("잘못된 상품 데이터 " + slot, error);
                    }
                }
                if (offers.putIfAbsent(slot, offer) != null) throw new InvalidConfigurationException("중복 슬롯 " + slot);
            }
            shops.put(NpcStore.key(id), snapshot(id, section.getString("title", id), offers));
        }
    }

    private int slot(Object configured, NavigableMap<Integer, Offer> offers) throws InvalidConfigurationException {
        if (configured == null) return nextSlot(offers);
        if (!(configured instanceof Integer slot) || slot < 1) {
            throw new InvalidConfigurationException("슬롯 번호는 1 이상이어야 합니다.");
        }
        return slot;
    }

    private int nextSlot(NavigableMap<Integer, Offer> offers) {
        int next = 1;
        for (int slot : offers.keySet()) {
            if (slot != next) break;
            next++;
        }
        return next;
    }

    private long price(Object value) throws InvalidConfigurationException {
        if (value == null) return 0;
        if (!(value instanceof Integer || value instanceof Long) || ((Number) value).longValue() < 0) {
            throw new InvalidConfigurationException("가격은 0 이상의 원 단위 금액이어야 합니다.");
        }
        return ((Number) value).longValue();
    }

    Shop get(String name) { return name == null ? null : shops.get(NpcStore.key(name)); }
    Shop forNpc(Npc npc) {
        Shop personal = get(npcKey(npc));
        if (personal != null) return personal;
        return get(npc.shop());
    }

    Shop editable(Npc npc) {
        Shop current = forNpc(npc);
        return snapshot(npcKey(npc), npc.name(), current == null ? new TreeMap<>() : current.offers());
    }

    private String npcKey(Npc npc) {
        return "npc-" + npc.id();
    }

    int register(Shop shop, String id, ItemStack sample, String label, long initialBuy) throws IOException {
        for (Offer offer : shop.offers().values()) {
            boolean same = id != null ? id.equals(offer.item())
                    : offer.template() != null && offer.storedStack().isSimilar(sample);
            if (same) throw new IllegalArgumentException("이미 " + offer.slot() + "번 슬롯에 등록된 상품입니다.");
        }
        int slot = nextSlot(shop.offers());
        String template = id == null ? Base64.getEncoder().encodeToString(sample.asOne().serializeAsBytes()) : null;
        update(shop, new Offer(slot, id, template, label, "", initialBuy, 0));
        return slot;
    }

    void update(Shop shop, Offer offer) throws IOException {
        NavigableMap<Integer, Offer> offers = new TreeMap<>(shop.offers());
        offers.put(offer.slot(), offer);
        save(snapshot(shop.id(), shop.title(), offers));
    }

    void remove(Shop shop, Offer offer) throws IOException {
        NavigableMap<Integer, Offer> offers = new TreeMap<>(shop.offers());
        if (!offers.remove(offer.slot(), offer)) {
            throw new IllegalArgumentException("등록된 아이템을 찾을 수 없습니다.");
        }
        save(snapshot(shop.id(), shop.title(), offers));
    }

    private void save(Shop changed) throws IOException {
        Map<String, Shop> updated = new LinkedHashMap<>(shops);
        updated.put(NpcStore.key(changed.id()), changed);

        YamlConfiguration yaml = new YamlConfiguration();
        ConfigurationSection entries = yaml.createSection("shops");
        for (Shop entry : updated.values()) {
            ConfigurationSection section = entries.createSection(entry.id());
            section.set("title", entry.title());
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Offer current : entry.offers().values()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("slot", current.slot());
                if (current.item() != null) row.put("item", current.item());
                else row.put("template", current.template());
                row.put("label", current.label());
                if (!current.grade().isEmpty()) row.put("grade", current.grade());
                if (current.buy() > 0) row.put("buy", current.buy());
                if (current.sell() > 0) row.put("sell", current.sell());
                rows.add(row);
            }
            section.set("offers", rows);
        }
        Path temp = Files.createTempFile(file.getParent(), "shop-", ".yml");
        try {
            yaml.save(temp.toFile());
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
        shops.put(NpcStore.key(changed.id()), changed);
    }

    private Shop snapshot(String id, String title, NavigableMap<Integer, Offer> offers) {
        return new Shop(id, title, java.util.Collections.unmodifiableNavigableMap(offers));
    }
}
