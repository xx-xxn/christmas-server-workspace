package kr.xmas.winternpc;
import org.bukkit.Bukkit;
final class VendorSkins {
    static void install(WinterNPC plugin, NpcStore store) {
        if (store == null) return;
        CosmeticShops menu = new CosmeticShops(plugin);
        Bukkit.getPluginManager().registerEvents(menu, plugin);
        Bukkit.getScheduler().runTask(plugin, () -> {
            set(plugin, store.find("칭호 상인"), "Aufie");
            set(plugin, store.find("치장 상인"), "mourpheuss");
        });
    }
    private static void set(WinterNPC plugin, NpcStore.Npc npc, String account) {
        if (npc != null && npc.skin() == null)
            plugin.changeSkin(npc, account, Bukkit.getConsoleSender());
    }
}
