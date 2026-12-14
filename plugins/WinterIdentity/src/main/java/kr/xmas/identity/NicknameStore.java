package kr.xmas.identity;

import java.io.IOException;
import java.nio.file.*;
import java.text.Normalizer;
import java.util.*;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class NicknameStore {
    private final Path file;
    private final Map<UUID,String> names = new HashMap<>();
    NicknameStore(Path file) throws IOException, InvalidConfigurationException {
        this.file = file;
        if (!Files.exists(file)) return;
        var yaml = YamlConfiguration.loadConfiguration(file.toFile());
        // Explicit load reports malformed YAML instead of silently replacing it.
        yaml.load(file.toFile());
        var section = yaml.getConfigurationSection("names");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            String name = clean(section.getString(key, ""));
            if (resolve(name) != null) throw new InvalidConfigurationException("중복 닉네임 " + name);
            names.put(UUID.fromString(key), name);
        }
    }
    static String clean(String name) {
        String result = Normalizer.normalize(name, Normalizer.Form.NFC);
        if (!result.matches("[가-힣A-Za-z0-9_]{2,12}") || !result.matches(".*[가-힣].*")) {
            throw new IllegalArgumentException("한글을 포함해 2~12자로 입력하세요. 공백·특수문자는 사용할 수 없습니다.");
        }
        return result;
    }
    String name(UUID id) { return names.get(id); }
    UUID resolve(String input) {
        return names.entrySet().stream().filter(e -> e.getValue().equalsIgnoreCase(input))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }
    List<String> names() { return names.values().stream().sorted().toList(); }
    void register(UUID id, String input) throws IOException {
        String name = clean(input);
        if (names.containsKey(id)) throw new IllegalArgumentException("이미 등록한 닉네임이 있습니다.");
        if (resolve(name) != null) throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
        names.put(id,name);
        try { save(); } catch (IOException error) { names.remove(id); throw error; }
    }
    private void save() throws IOException {
        var yaml = new YamlConfiguration();
        names.forEach((id,name) -> yaml.set("names." + id,name));
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(),"nicknames-",".tmp");
        try { yaml.save(temp.toFile()); Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
        finally { Files.deleteIfExists(temp); }
    }
}
