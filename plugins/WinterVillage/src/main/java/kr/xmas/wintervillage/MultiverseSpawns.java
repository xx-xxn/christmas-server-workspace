package kr.xmas.wintervillage;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;
import org.mvplugins.multiverse.core.MultiverseCoreApi;
import org.mvplugins.multiverse.core.world.MultiverseWorld;

final class MultiverseSpawns {
    private MultiverseSpawns() {}

    private static boolean available(JavaPlugin plugin) {
        return plugin.getServer().getPluginManager().isPluginEnabled("Multiverse-Core")
                && MultiverseCoreApi.isLoaded();
    }

    static List<String> names(JavaPlugin plugin) {
        if (!available(plugin)) return List.of();
        return MultiverseCoreApi.get().getWorldManager().getWorlds().stream()
                .map(MultiverseWorld::getName).sorted().toList();
    }

    static String worldName(JavaPlugin plugin, String input) {
        if (!available(plugin)) return null;
        return MultiverseCoreApi.get().getWorldManager().getWorldByNameOrAlias(input)
                .map(MultiverseWorld::getName).getOrNull();
    }

    static Location spawn(JavaPlugin plugin, String name) {
        if (!available(plugin) || name == null) return null;
        return MultiverseCoreApi.get().getWorldManager().getWorld(name)
                .filter(MultiverseWorld::isLoaded).map(MultiverseWorld::getSpawnLocation).getOrNull();
    }
}
