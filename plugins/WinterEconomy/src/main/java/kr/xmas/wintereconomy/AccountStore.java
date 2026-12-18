package kr.xmas.wintereconomy;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class AccountStore {
    record Account(String name, long balance) {
        Account withBalance(long balance) { return new Account(name, balance); }
    }

    record ArcadeToken(UUID owner, long amount) {}

    private final Map<UUID, ArcadeToken> tokens = new LinkedHashMap<>();
    private final Path file;
    private final Map<UUID, Account> accounts = new LinkedHashMap<>();

    AccountStore(Path file) {
        this.file = file;
    }

    ArcadeToken token(UUID id) { return tokens.get(id); }

    Map<UUID, Long> outstanding(UUID owner) {
        Map<UUID, Long> result = new LinkedHashMap<>();
        tokens.forEach((id, token) -> {
            if (token.owner().equals(owner)) result.put(id, token.amount());
        });
        return result;
    }

    Account get(UUID id) { return accounts.get(id); }

    Map.Entry<UUID, Account> byName(String name) {
        Map.Entry<UUID, Account> matched = null;
        for (Map.Entry<UUID, Account> entry : accounts.entrySet()) {
            if (!entry.getValue().name().equalsIgnoreCase(name)) continue;
            if (matched != null) return null;
            matched = entry;
        }
        return matched;
    }

    void load() throws IOException, InvalidConfigurationException {
        if (!Files.exists(file)) return;
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file.toFile());
        ConfigurationSection section = yaml.getConfigurationSection("accounts");
        if (section == null || yaml.getInt("schema") != 1) {
            throw new InvalidConfigurationException("지원하지 않는 잔액 파일 형식입니다.");
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection record = section.getConfigurationSection(key);
            String name = record == null ? null : record.getString("name");
            Object value = record == null ? null : record.get("balance");
            if (name == null || name.isBlank() || !(value instanceof Integer || value instanceof Long)
                    || ((Number) value).longValue() < 0) {
                throw new InvalidConfigurationException("잘못된 계좌 데이터 " + key);
            }
            accounts.put(UUID.fromString(key), new Account(name, ((Number) value).longValue()));
        }
        ConfigurationSection tokenSection = yaml.getConfigurationSection("arcade-tokens");
        if (tokenSection != null) {
            for (String key : tokenSection.getKeys(false)) {
                long amount = tokenSection.getLong(key + ".amount");
                String owner = tokenSection.getString(key + ".owner");
                if (amount <= 0 || owner == null) throw new InvalidConfigurationException("잘못된 룰렛 토큰 " + key);
                tokens.put(UUID.fromString(key), new ArcadeToken(UUID.fromString(owner), amount));
            }
        }
    }

    void commit(Map<UUID, Account> changes) throws IOException {
        commit(changes, null, null);
    }

    void commit(Map<UUID, Account> changes, UUID tokenId, ArcadeToken token) throws IOException {
        Map<UUID, ArcadeToken> tokenSnapshot = new LinkedHashMap<>(tokens);
        if (tokenId != null) {
            if (token == null) tokenSnapshot.remove(tokenId);
            else tokenSnapshot.put(tokenId, token);
        }
        Map<UUID, Account> snapshot = new LinkedHashMap<>(accounts);
        snapshot.putAll(changes);
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("schema", 1);
        ConfigurationSection section = yaml.createSection("accounts");
        for (Map.Entry<UUID, Account> entry : snapshot.entrySet()) {
            ConfigurationSection node = section.createSection(entry.getKey().toString());
            node.set("name", entry.getValue().name());
            node.set("balance", entry.getValue().balance());
        }

        ConfigurationSection tokenSection = yaml.createSection("arcade-tokens");
        tokenSnapshot.forEach((id, outstanding) -> {
            tokenSection.set(id + ".owner", outstanding.owner().toString());
            tokenSection.set(id + ".amount", outstanding.amount());
        });

        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "balances-", ".tmp");
        try {
            yaml.save(temp.toFile());
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
        accounts.putAll(changes);
        tokens.clear();
        tokens.putAll(tokenSnapshot);
    }
}
