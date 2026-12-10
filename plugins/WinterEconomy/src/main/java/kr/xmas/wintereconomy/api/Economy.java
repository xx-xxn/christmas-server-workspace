package kr.xmas.wintereconomy.api;

import java.util.OptionalLong;
import java.util.UUID;

/** A Bukkit service for existing player accounts. Call from the server thread. */
public interface Economy {
    enum Result {
        SUCCESS, INVALID_AMOUNT, UNKNOWN_ACCOUNT, SAME_ACCOUNT, INSUFFICIENT_FUNDS, BALANCE_LIMIT, SAVE_FAILED
    }

    OptionalLong balance(UUID player);
    Result deposit(UUID player, long won);
    Result withdraw(UUID player, long won);
    Result transfer(UUID sender, UUID recipient, long won);
}
