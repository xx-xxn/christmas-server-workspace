package kr.xmas.winternpc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class ShopLimits {
    record Stock(int limit, int remaining) {
        int maximumOrder(int maximum) { return limit == 0 ? maximum : Math.min(remaining, maximum); }
        String label() { return remaining == 0 ? "구매 한도에 도달했습니다." : "남은 구매 가능 수량 " + remaining + " / " + limit + "개"; }
    }

    private final Path file;
    private final YamlConfiguration data = new YamlConfiguration();

    ShopLimits(Path file) throws IOException, InvalidConfigurationException {
        this.file = file;
        if (Files.exists(file)) data.load(file.toFile());
    }

    private static String key(UUID npc, ShopCatalog.Offer offer) {
        String item = offer.item() == null ? "stack:" + offer.template() : "item:" + offer.item();
        return "shops." + npc + "." + UUID.nameUUIDFromBytes(item.getBytes(StandardCharsets.UTF_8));
    }

    Stock stock(UUID npc, ShopCatalog.Offer offer, UUID player) {
        String key = key(npc, offer);
        int limit = data.getInt(key + ".limit");
        int used = data.getInt(key + ".purchased." + player);
        return new Stock(limit, Math.max(0, limit - used));
    }

    void set(UUID npc, ShopCatalog.Offer offer, int limit) throws IOException {
        persist(key(npc, offer) + ".limit", limit == 0 ? null : limit);
    }

    void record(UUID npc, ShopCatalog.Offer offer, UUID player, int change) throws IOException {
        String path = key(npc, offer) + ".purchased." + player;
        int total = Math.addExact(data.getInt(path), change);
        persist(path, total == 0 ? null : total);
    }

    private void persist(String path, Integer value) throws IOException {
        Object old = data.get(path);
        data.set(path, value);
        try {
            Path temporary = Files.createTempFile(file.getParent(), "shop-limits-", ".tmp");
            try {
                data.save(temporary.toFile());
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException error) {
            data.set(path, old);
            throw error;
        }
    }
}
