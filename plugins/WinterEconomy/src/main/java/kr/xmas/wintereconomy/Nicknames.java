package kr.xmas.wintereconomy;

import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

final class Nicknames {
    private static Object call(String method, Class<?>[] types, Object... args) {
        var provider = Bukkit.getPluginManager().getPlugin("WinterIdentity");
        if (provider == null || !provider.isEnabled()) return null;
        try { return provider.getClass().getMethod(method, types).invoke(provider,args); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("한글 닉네임 연동 실패",error); }
    }
    static UUID resolve(String name) { return (UUID) call("resolve",new Class<?>[]{String.class},name); }
    static String name(Player player) { return name(player.getUniqueId(),player.getName()); }
    static String name(UUID id,String fallback) {
        Object result=call("nickname",new Class<?>[]{UUID.class},id);
        return result instanceof String text ? text : fallback;
    }
    static List<String> online() {
        return Bukkit.getOnlinePlayers().stream().map(Nicknames::name).toList();
    }
    @SuppressWarnings("unchecked")
    static List<String> registered() {
        Object result=call("registeredNames",new Class<?>[0]);
        return result instanceof List<?> list ? (List<String>) list : List.of();
    }
}
