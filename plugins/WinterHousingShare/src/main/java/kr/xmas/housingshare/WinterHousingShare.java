package kr.xmas.housingshare;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.managers.storage.StorageException;
import java.lang.reflect.InvocationTargetException;
import java.util.*;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class WinterHousingShare extends JavaPlugin implements CommandExecutor, TabCompleter {
    @Override public void onEnable() {
        var command = Objects.requireNonNull(getCommand("집터"));
        command.setExecutor(this); command.setTabCompleter(this);
    }
    private Object identity(String method, Class<?> type, Object input) {
        var plugin = getServer().getPluginManager().getPlugin("WinterIdentity");
        if (plugin == null || !plugin.isEnabled()) return null;
        try { return plugin.getClass().getMethod(method, type).invoke(plugin, input); }
        catch (ReflectiveOperationException error) { getLogger().log(Level.WARNING, "한글 닉네임 연동 실패", error); return null; }
    }
    private UUID resolve(String input) {
        Object known = identity("resolve", String.class, input);
        if (known instanceof UUID id) return id;
        var online = getServer().getPlayerExact(input);
        if (online != null) return online.getUniqueId();
        // Cached lookup avoids creating a new account or blocking for a remote profile lookup.
        var cached = getServer().getOfflinePlayerIfCached(input);
        if (cached != null) return cached.getUniqueId();
        return Arrays.stream(getServer().getOfflinePlayers()).filter(p -> p.getName() != null && p.getName().equalsIgnoreCase(input))
                .map(OfflinePlayer::getUniqueId).findFirst().orElse(null);
    }
    private String display(UUID id) {
        Object value = identity("nickname", UUID.class, id);
        String account = Bukkit.getOfflinePlayer(id).getName();
        if (value instanceof String name && !name.isBlank())
            return account != null && !account.equals(name) ? name + " (" + account + ")" : name;
        return account == null ? id.toString() : account;
    }
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) { sender.sendMessage("게임에서 자신의 집터 위에 서서 사용하세요."); return true; }
        if (!sender.hasPermission("winterhousing.share")) { sender.sendMessage("집터 공동 사용 명령 권한이 없습니다."); return true; }
        boolean list = args.length == 1 && args[0].equals("멤버");
        boolean edit = args.length == 2 && (args[0].equals("초대") || args[0].equals("추방"));
        if (!list && !edit) { sender.sendMessage("/집터 초대 <한글 닉네임 또는 영문 계정명> · /집터 추방 <이름> · /집터 멤버"); return true; }
        var point = player.getLocation(); int x = point.getBlockX() >> 4, z = point.getBlockZ() >> 4;
        var manager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(player.getWorld()));
        var region = manager == null ? null : manager.getRegion("winterhousing_" + x + "_" + z);
        if (region == null || region.getMinimumPoint().x() != (x << 4) || region.getMaximumPoint().x() != (x << 4) + 15
                || region.getMinimumPoint().z() != (z << 4) || region.getMaximumPoint().z() != (z << 4) + 15) {
            sender.sendMessage("집문서로 구매한 자신의 집터 청크 위에서 사용하세요."); return true;
        }
        try {
            MemberAccess.requireOwner(region, player.getUniqueId());
            if (list) {
                var names = new ArrayList<String>();
                region.getMembers().getUniqueIds().stream().map(this::display).sorted().forEach(names::add);
                region.getMembers().getPlayers().stream().sorted().forEach(names::add);
                sender.sendMessage("현재 청크 " + x + ", " + z + " 공동 사용자: " + (names.isEmpty() ? "없음" : String.join(", ", names)));
                if (!region.getMembers().getGroups().isEmpty()) sender.sendMessage("관리자가 지정한 그룹: " + String.join(", ", region.getMembers().getGroups()));
                return true;
            }
            UUID target = resolve(args[1]);
            if (target == null) { sender.sendMessage("해당 사용자를 찾지 못했습니다. 등록된 한글 닉네임 또는 서버에 접속한 영문 계정명을 입력하세요."); return true; }
            boolean add = args[0].equals("초대");
            boolean changed = MemberAccess.change(region, player.getUniqueId(), target, Bukkit.getOfflinePlayer(target).getName(), add, manager::saveChanges);
            sender.sendMessage(changed ? display(target) + (add ? "님을 현재 청크의 공동 사용자로 추가했습니다." : "님의 현재 청크 공동 사용 권한을 제거했습니다.")
                    : (add ? "이미 현재 청크의 공동 사용자입니다." : "현재 청크의 공동 사용자가 아닙니다."));
        } catch (IllegalArgumentException error) { sender.sendMessage(error.getMessage()); }
        catch (StorageException error) { getLogger().log(Level.SEVERE, "집터 공동 사용자 저장 실패", error); sender.sendMessage("권한을 저장하지 못해 변경을 취소했습니다. 관리자에게 문의하세요."); }
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player) || !sender.hasPermission("winterhousing.share")) return List.of();
        if (args.length == 1) return List.of("초대", "추방", "멤버").stream().filter(s -> s.startsWith(args[0])).toList();
        if (args.length != 2 || !(args[0].equals("초대") || args[0].equals("추방"))) return List.of();
        var candidates = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        getServer().getOnlinePlayers().stream().map(Player::getName).forEach(candidates::add);
        Arrays.stream(getServer().getOfflinePlayers()).map(OfflinePlayer::getName).filter(Objects::nonNull).forEach(candidates::add);
        var identity = getServer().getPluginManager().getPlugin("WinterIdentity");
        if (identity != null && identity.isEnabled()) try {
            Object value = identity.getClass().getMethod("registeredNames").invoke(identity);
            if (value instanceof Collection<?> names) for (Object name : names) if (name instanceof String s) candidates.add(s);
        } catch (ReflectiveOperationException error) { getLogger().log(Level.WARNING, "닉네임 자동완성 연동 실패", error); }
        String prefix = args[1].toLowerCase(Locale.ROOT);
        return candidates.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
