package kr.xmas.wintereconomy;

import java.io.IOException;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import kr.xmas.wintereconomy.AccountStore.Account;
import kr.xmas.wintereconomy.api.Economy;
import kr.xmas.wintereconomy.api.ArcadeEconomy;
import org.bukkit.Bukkit;

final class Ledger implements Economy, ArcadeEconomy {
    private final AccountStore store;
    private final long startingBalance;
    private final Consumer<UUID> updated;
    private final Logger logger;

    Ledger(AccountStore store, long startingBalance, Consumer<UUID> updated, Logger logger) {
        this.store = store;
        this.startingBalance = startingBalance;
        this.updated = updated;
        this.logger = logger;
    }

    boolean ensureAccount(UUID id, String name) {
        checkThread();
        Account account = store.get(id);
        if (account != null && account.name().equals(name)) return true;
        long balance = account == null ? startingBalance : account.balance();
        return persist(Map.of(id, new Account(name, balance))) == Result.SUCCESS;
    }

    @Override
    public OptionalLong balance(UUID id) {
        checkThread();
        Account account = store.get(id);
        return account == null ? OptionalLong.empty() : OptionalLong.of(account.balance());
    }

    @Override
    public Result deposit(UUID id, long won) {
        return adjust(id, won, true);
    }

    @Override
    public Result withdraw(UUID id, long won) {
        return adjust(id, won, false);
    }

    private Result adjust(UUID id, long amount, boolean credit) {
        checkThread();
        if (amount <= 0) return Result.INVALID_AMOUNT;
        Account account = store.get(id);
        if (account == null) return Result.UNKNOWN_ACCOUNT;
        if (!credit && account.balance() < amount) return Result.INSUFFICIENT_FUNDS;
        if (credit && account.balance() > Long.MAX_VALUE - amount) return Result.BALANCE_LIMIT;
        return persist(Map.of(id, account.withBalance(credit ? account.balance() + amount : account.balance() - amount)));
    }

    @Override
    public Result transfer(UUID sender, UUID recipient, long amount) {
        checkThread();
        if (amount <= 0) return Result.INVALID_AMOUNT;
        if (sender.equals(recipient)) return Result.SAME_ACCOUNT;
        Account source = store.get(sender);
        Account destination = store.get(recipient);
        if (source == null || destination == null) return Result.UNKNOWN_ACCOUNT;
        if (source.balance() < amount) return Result.INSUFFICIENT_FUNDS;
        if (destination.balance() > Long.MAX_VALUE - amount) return Result.BALANCE_LIMIT;
        return persist(Map.of(sender, source.withBalance(source.balance() - amount),
                recipient, destination.withBalance(destination.balance() + amount)));
    }

    @Override
    public Result issue(UUID owner, UUID token, long amount) {
        checkThread();
        if (amount <= 0 || store.token(token) != null) return Result.INVALID_AMOUNT;
        Account account = store.get(owner);
        if (account == null) return Result.UNKNOWN_ACCOUNT;
        if (account.balance() < amount) return Result.INSUFFICIENT_FUNDS;
        return persist(Map.of(owner, account.withBalance(account.balance() - amount)), token,
            new AccountStore.ArcadeToken(owner, amount));
    }

    @Override
    public Result redeem(UUID owner, UUID token, long amount, long payout) {
        checkThread();
        var entry = store.token(token);
        if (entry == null || !entry.owner().equals(owner) || entry.amount() != amount || payout < 0) {
            return Result.INVALID_AMOUNT;
        }
        Account account = store.get(owner);
        if (account == null) return Result.UNKNOWN_ACCOUNT;
        if (account.balance() > Long.MAX_VALUE - payout) return Result.BALANCE_LIMIT;
        return persist(Map.of(owner, account.withBalance(account.balance() + payout)), token, null);
    }

    @Override
    public Map<UUID, Long> outstanding(UUID owner) {
        checkThread();
        return store.outstanding(owner);
    }

    private Result persist(Map<UUID, Account> changes) {
        return persist(changes, null, null);
    }

    private Result persist(Map<UUID, Account> changes, UUID token, AccountStore.ArcadeToken entry) {
        try {
            store.commit(changes, token, entry);
        } catch (IOException error) {
            logger.log(Level.SEVERE, "잔액 저장에 실패했습니다.", error);
            return Result.SAVE_FAILED;
        }
        for (UUID id : changes.keySet()) {
            try {
                updated.accept(id);
            } catch (RuntimeException error) {
                logger.log(Level.WARNING, "잔액은 저장했으나 화면을 갱신하지 못했습니다.", error);
            }
        }
        return Result.SUCCESS;
    }

    private static void checkThread() {
        if (!Bukkit.isPrimaryThread()) throw new IllegalStateException("Economy service requires the server thread");
    }
}
