package kr.xmas.winternpc;
import com.sk89q.worldguard.protection.managers.RegionManager;
import org.bukkit.entity.Player;
public final class PlotLimit {
    public static boolean full(RegionManager manager, Player player) {
        if (manager == null) return false;
        int count=0;
        for (var r : manager.getRegions().values()) {
            if (r.getId().startsWith("winterhousing_") && r.getOwners().getUniqueIds().contains(player.getUniqueId()) && ++count>=6) {
                player.sendMessage("집터는 한 사람당 최대 6청크까지 보유할 수 있습니다. 집문서는 소모되지 않았습니다.");
                return true;
            }
        }
        return false;
    }
}
