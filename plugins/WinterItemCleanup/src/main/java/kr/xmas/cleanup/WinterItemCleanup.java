package kr.xmas.cleanup;

import net.kyori.adventure.text.Component;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class WinterItemCleanup extends JavaPlugin {
    private static final int INTERVAL_SECONDS = 600;
    private static final long TICKS_PER_SECOND = 20L;
    private int remainingSeconds;

    @Override
    public void onEnable() {
        remainingSeconds = INTERVAL_SECONDS;
        getServer().getScheduler().runTaskTimer(
                this, this::advanceCountdown, TICKS_PER_SECOND, TICKS_PER_SECOND);
    }

    private void advanceCountdown() {
        remainingSeconds--;
        switch (remainingSeconds) {
            case 60 -> announce("[아이템 정리] 1분 후 바닥의 아이템을 정리합니다.");
            case 30 -> announce("[아이템 정리] 30초 후 바닥의 아이템을 정리합니다.");
            case 5 -> announce("[아이템 정리] 5초 후 바닥의 아이템을 정리합니다.");
            case 0 -> {
                long removed = removeDroppedItems();
                remainingSeconds = INTERVAL_SECONDS;
                announce(removed + "개의 아이템을 정리했습니다.");
            }
            default -> { }
        }
    }

    private long removeDroppedItems() {
        long removed = 0L;
        for (World world : getServer().getWorlds()) {
            for (Item item : world.getEntitiesByClass(Item.class)) {
                if (item.isValid()) {
                    removed += item.getItemStack().getAmount();
                    item.remove();
                }
            }
        }
        return removed;
    }

    private void announce(String message) {
        Server server = getServer();
        Component component = Component.text(message);
        for (Player player : server.getOnlinePlayers()) {
            player.sendMessage(component);
        }
        getLogger().info(message);
    }
}
