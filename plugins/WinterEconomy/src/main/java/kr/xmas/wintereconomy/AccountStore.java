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

    private final Path file;
    private final Map<UUID, Account> accounts = new LinkedHashMap<>();

    AccountStore(Path file) {
        this.file = file;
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
    }

    void commit(Map<UUID, Account> changes) throws IOException {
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
    }
}
