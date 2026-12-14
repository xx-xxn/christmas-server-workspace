package kr.xmas.winternpc;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class LandDeeds {
    static final String ID = "winterhousing:land_deed";
    private final WinterNPC plugin;
    private final Path file;
    private final YamlConfiguration state = new YamlConfiguration();

    LandDeeds(WinterNPC plugin) throws IOException, InvalidConfigurationException {
        this.plugin = plugin;
        file = plugin.getDataFolder().toPath().resolve("land-purchases.yml");
        if (Files.exists(file)) state.load(file.toFile());
    }

    long initialPrice() {
        return Math.max(1, plugin.getConfig().getLong("housing.first-purchase-price",
                plugin.getConfig().getLong("housing.initial-price", 25_000)));
    }

    long count(UUID player) {
        return Math.max(0, state.getLong("counts." + player));
    }

    long quote(UUID player, int quantity) {
        double configured = plugin.getConfig().getDouble("housing.price-multiplier", 2);
        BigDecimal growth = BigDecimal.valueOf(Double.isFinite(configured) ? Math.clamp(configured, 1.01, 100) : 2);
        BigDecimal first = BigDecimal.valueOf(initialPrice());
        BigDecimal repeat = plugin.getConfig().contains("housing.first-purchase-price", true)
                ? BigDecimal.valueOf(Math.max(1, plugin.getConfig().getLong("housing.initial-price", 25_000)))
                : first.multiply(growth, java.math.MathContext.DECIMAL128);
        return quotePrices(first, repeat, growth, count(player), quantity);
    }

    static long quotePrices(BigDecimal first, BigDecimal repeat, BigDecimal growth, long bought, int quantity) {
        if (quantity < 1) return -1;
        BigDecimal cap = BigDecimal.valueOf(Long.MAX_VALUE);
        BigDecimal unit = bought == 0 ? first : repeat;
        for (long i = 1; i < bought; i++) {
            unit = unit.multiply(growth, java.math.MathContext.DECIMAL128);
            if (unit.compareTo(cap) > 0) return -1;
        }
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < quantity; i++) {
            total = total.add(unit.setScale(0, RoundingMode.HALF_UP));
            if (total.compareTo(cap) > 0) return -1;
            unit = bought == 0 && i == 0 ? repeat : unit.multiply(growth, java.math.MathContext.DECIMAL128);
        }
        return total.longValueExact();
    }

    void change(UUID player, int delta) throws IOException {
        String key = "counts." + player;
        long previous = count(player);
        long updated = Math.max(0, Math.addExact(previous, delta));
        if (previous == updated) return;
        state.set(key, updated == 0 ? null : updated);
        Path temp = null;
        try {
            temp = Files.createTempFile(file.getParent(), "land-purchases-", ".tmp");
            state.save(temp.toFile());
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException error) {
            state.set(key, previous == 0 ? null : previous);
            throw error;
        } finally {
            if (temp != null) {
                try { Files.deleteIfExists(temp); }
                catch (IOException error) { plugin.getLogger().warning("집문서 임시 파일을 지우지 못했습니다."); }
            }
        }
    }
}
