package kr.xmas.housingshare;

import com.sk89q.worldguard.domains.DefaultDomain;
import com.sk89q.worldguard.protection.managers.storage.StorageException;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import java.util.UUID;

final class MemberAccess {
    @FunctionalInterface interface Save { void run() throws StorageException; }
    static void requireOwner(ProtectedRegion region, UUID actor) {
        if (!region.getOwners().getUniqueIds().contains(actor))
            throw new IllegalArgumentException("현재 청크의 집주인만 공동 사용자를 관리할 수 있습니다.");
    }
    static boolean change(ProtectedRegion region, UUID actor, UUID target, String account, boolean add, Save save) throws StorageException {
        requireOwner(region, actor);
        if (region.getOwners().getUniqueIds().contains(target))
            throw new IllegalArgumentException("집주인은 공동 사용자로 추가하거나 추방할 수 없습니다.");
        var before = new DefaultDomain(region.getMembers());
        boolean present = before.contains(target) || (account != null && before.contains(account));
        if (present == add) return false;
        if (add) region.getMembers().addPlayer(target);
        else {
            region.getMembers().removePlayer(target);
            if (account != null) region.getMembers().removePlayer(account);
        }
        try { save.run(); }
        catch (StorageException error) {
            region.setMembers(before);
            try { save.run(); } catch (StorageException rollback) { if (rollback != error) error.addSuppressed(rollback); }
            throw error;
        }
        return true;
    }
}
