package kr.xmas.wintereconomy.api;

import java.util.Map;
import java.util.UUID;

/** Token and balance changes share one durable commit. Call on the server thread. */
public interface ArcadeEconomy {
    Economy.Result issue(UUID owner, UUID token, long amount);
    Economy.Result redeem(UUID owner, UUID token, long amount, long payout);
    Map<UUID, Long> outstanding(UUID owner);
}
