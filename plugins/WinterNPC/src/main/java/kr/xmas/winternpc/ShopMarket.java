package kr.xmas.winternpc;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import kr.xmas.winternpc.ShopCatalog.Offer;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class ShopMarket {
    private record Key(UUID npc, int slot) {}
    private static final int NEUTRAL = 10_000;
    private static final class Window {
        long previousCount = -1;
        long previousTotal = -1;
        long count;
        long total;
        int factor = NEUTRAL;

        Window copy() {
            Window copy = new Window();
            copy.previousCount = previousCount;
            copy.previousTotal = previousTotal;
            copy.count = count;
            copy.total = total;
            copy.factor = factor;
            return copy;
        }

        void rotate(boolean byTotal, int step, int limit) {
            long previous = byTotal ? previousTotal : previousCount;
            long current = byTotal ? total : count;
            if (previous >= 0 && previous != current) {
                double difference = (double) (previous - current) / Math.max(previous, current);
                int movement = (int) Math.round(factor * (step / 100.0) * difference);
                factor = Math.clamp(factor + movement, NEUTRAL - limit * 100, NEUTRAL + limit * 100);
            }
            previousCount = count;
            previousTotal = total;
            count = 0;
            total = 0;
        }
    }

    private final Path file;
    private final java.util.Set<UUID> enabledNpcs = new java.util.HashSet<>();
    private final Map<Key, Window> windows = new HashMap<>();
    private int minutes = 10;
    private int remaining = 600;
    private int step = 5;
    private int limit = 20;
    private boolean byTotal;

    ShopMarket(Path file) throws IOException, InvalidConfigurationException {
        this.file = file;
        if (file == null || !Files.exists(file)) return;
        var yaml = new YamlConfiguration();
        yaml.load(file.toFile());
        minutes = Math.clamp(yaml.getInt("interval-minutes", 10), 1, 1440);
        remaining = Math.clamp(yaml.getInt("remaining-seconds", minutes * 60), 1, minutes * 60);
        step = Math.clamp(yaml.getInt("step-percent", 5), 0, 100);
        limit = Math.clamp(yaml.getInt("limit-percent", 20), 0, 99);
        byTotal = yaml.getBoolean("by-total");
        for (String id : yaml.getStringList("enabled-npcs")) {
            try { enabledNpcs.add(UUID.fromString(id)); }
            catch (IllegalArgumentException error) { throw new InvalidConfigurationException("시세 NPC ID가 올바르지 않습니다.", error); }
        }
        for (var row : yaml.getMapList("products")) {
            try {
                Key key = new Key(UUID.fromString((String) row.get("npc")), ((Number) row.get("slot")).intValue());
                Window window = new Window();
                window.previousCount = number(row, "previous-count", -1);
                window.previousTotal = number(row, "previous-total", -1);
                window.count = number(row, "count", 0);
                window.total = number(row, "total", 0);
                window.factor = (int) Math.clamp((row.get("factor") instanceof Number factor ? factor.longValue() : NEUTRAL), NEUTRAL - limit * 100, NEUTRAL + limit * 100);
                windows.put(key, window);
            } catch (RuntimeException error) {
                throw new InvalidConfigurationException("상점 가격 변동의 상품 기록이 올바르지 않습니다.", error);
            }
        }
    }

    private static long number(Map<?, ?> row, String key, long fallback) {
        return row.get(key) instanceof Number n ? Math.max(fallback, n.longValue()) : fallback;
    }

    long price(UUID npc, Offer offer, boolean selling) {
        long base = offer.price(selling);
        if (!enabled(npc)) return base;
        Window window = windows.get(new Key(npc, offer.slot()));
        if (base == 0 || window == null || window.factor == NEUTRAL) return base;
        return BigDecimal.valueOf(base).multiply(BigDecimal.valueOf(window.factor, 4))
                .setScale(0, RoundingMode.HALF_UP).min(BigDecimal.valueOf(Long.MAX_VALUE))
                .max(BigDecimal.ONE).longValueExact();
    }

    void record(UUID npc, int slot, int count, long total) {
        if (!enabled(npc)) return;
        Window window = windows.computeIfAbsent(new Key(npc, slot), key -> new Window());
        window.count += Math.min(Long.MAX_VALUE - window.count, count);
        window.total += Math.min(Long.MAX_VALUE - window.total, total);
    }

    void forget(UUID npc, int slot) { windows.remove(new Key(npc, slot)); }

    void tick() throws IOException {
        if (--remaining > 0) return;
        windows.forEach((key, window) -> {
            if (enabled(key.npc())) window.rotate(byTotal, step, limit);
        });
        remaining = minutes * 60;
        save();
    }

    boolean enabled(UUID npc) { return enabledNpcs.contains(npc); }

    String countdown(UUID npc) {
        return enabled(npc) ? String.format(java.util.Locale.ROOT, "다음 시세 변동 %02d:%02d", remaining / 60, remaining % 60)
                : "고정 가격 상점";
    }

    void setEnabled(UUID npc, boolean enabled) throws IOException {
        if (enabled(npc) == enabled) return;
        Map<Key, Window> previous = new HashMap<>();
        windows.forEach((key, value) -> { if (key.npc().equals(npc)) previous.put(key, value.copy()); });
        if (enabled) enabledNpcs.add(npc); else enabledNpcs.remove(npc);
        windows.keySet().removeIf(key -> key.npc().equals(npc));
        try { save(); }
        catch (IOException error) {
            if (enabled) enabledNpcs.remove(npc); else enabledNpcs.add(npc);
            windows.putAll(previous);
            throw error;
        }
    }

    String settings() {
        return minutes + "분 · " + (byTotal ? "판매총액" : "판매량") + " · 회당 최대 " + step
                + "% · 기준가 대비 ±" + limit + "% · 다음 변동 " + remaining + "초 후";
    }

    void configure(String option, String value) throws IOException {
        int oldMinutes = minutes;
        int oldRemaining = remaining;
        int oldStep = step;
        int oldLimit = limit;
        boolean oldBasis = byTotal;
        Map<Key, Window> oldWindows = new HashMap<>();
        windows.forEach((key, window) -> oldWindows.put(key, window.copy()));
        switch (option) {
            case "간격" -> {
                minutes = range(value, 1, 1440);
                remaining = minutes * 60;
                for (Window window : windows.values()) {
                    window.previousCount = -1;
                    window.previousTotal = -1;
                    window.count = 0;
                    window.total = 0;
                }
            }
            case "기준" -> {
                if (!value.equals("판매량") && !value.equals("판매총액")) {
                    throw new IllegalArgumentException("판매량 또는 판매총액을 입력하세요.");
                }
                byTotal = value.equals("판매총액");
            }
            case "변동폭" -> step = range(value, 0, 100);
            case "한도" -> {
                limit = range(value, 0, 99);
                windows.values().forEach(window ->
                        window.factor = Math.clamp(window.factor, NEUTRAL - limit * 100, NEUTRAL + limit * 100));
            }
            default -> throw new IllegalArgumentException("/상점 변동 <간격|기준|변동폭|한도> <값>");
        }
        try {
            save();
        } catch (IOException error) {
            minutes = oldMinutes;
            remaining = oldRemaining;
            step = oldStep;
            limit = oldLimit;
            byTotal = oldBasis;
            windows.clear();
            windows.putAll(oldWindows);
            throw error;
        }
    }

    private static int range(String value, int min, int max) {
        try {
            int result = Integer.parseInt(value);
            if (result >= min && result <= max) return result;
        } catch (NumberFormatException ignored) {
            // Use the same guidance for malformed and out-of-range input.
        }
        throw new IllegalArgumentException(min + "부터 " + max + " 사이 숫자를 입력하세요.");
    }

    void save() throws IOException {
        if (file == null) return;
        var yaml = new YamlConfiguration();
        yaml.set("enabled-npcs", enabledNpcs.stream().map(UUID::toString).sorted().toList());
        yaml.set("interval-minutes", minutes);
        yaml.set("remaining-seconds", remaining);
        yaml.set("step-percent", step);
        yaml.set("limit-percent", limit);
        yaml.set("by-total", byTotal);
        yaml.set("products", windows.entrySet().stream().map(entry -> {
            Key key = entry.getKey();
            Window window = entry.getValue();
            return Map.of("npc", key.npc().toString(), "slot", key.slot(), "factor", window.factor,
                    "count", window.count, "total", window.total, "previous-count", window.previousCount,
                    "previous-total", window.previousTotal);
        }).toList());
        Path temp = Files.createTempFile(file.getParent(), "shop-market-", ".yml");
        try {
            yaml.save(temp.toFile());
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
