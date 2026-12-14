package kr.xmas.wintereconomy;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.regex.Pattern;
import kr.xmas.wintereconomy.AccountStore.Account;
import kr.xmas.wintereconomy.api.Economy.Result;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class MoneyCommands {
    static final String ADMIN = "wintereconomy.admin";
    private static final String INVALID_AMOUNT = "1원 이상의 금액을 보낼 수 있습니다.";
    private static final Pattern AMOUNT = Pattern.compile("[0-9]+|[0-9]{1,3}(,[0-9]{3})+");
    private record Target(UUID id, String name) {}

    private final WinterEconomy plugin;
    private final AccountStore store;
    private final Ledger ledger;

    MoneyCommands(WinterEconomy plugin, AccountStore store, Ledger ledger) {
        this.plugin = plugin;
        this.store = store;
        this.ledger = ledger;
    }

    void register(Commands registrar) {
        var root = Commands.literal("돈").executes(ctx -> balance(ctx.getSource().getSender()))
                .then(Commands.literal("목록").executes(ctx -> help(ctx.getSource().getSender())))
                .then(playerCommand("송금", false))
                .then(playerCommand("지급", true))
                .then(playerCommand("차감", true));
        plugin.getLogger().info("등록된 이코노미 명령어 " + registrar.register(root.build(), "잔액 확인 및 송금"));
    }

    private LiteralArgumentBuilder<CommandSourceStack> playerCommand(String operation, boolean admin) {
        var command = Commands.literal(operation);
        if (admin) command.requires(source -> source.getSender().hasPermission(ADMIN));
        return command.executes(ctx -> usage(ctx.getSource().getSender(), operation))
                .then(Commands.argument("대상과금액", StringArgumentType.greedyString())
                        .suggests((ctx, suggestions) -> {
                            String prefix=suggestions.getRemainingLowerCase();
                            if (!prefix.contains(" ")) {
                                java.util.stream.Stream.concat(Nicknames.online().stream(), Nicknames.registered().stream())
                                        .distinct().filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                                        .forEach(suggestions::suggest);
                            }
                            return suggestions.buildFuture();
                        })
                        .executes(ctx -> {
                            String raw=StringArgumentType.getString(ctx,"대상과금액").strip();
                            String[] parts=raw.split("\\s+",2);
                            if(parts.length!=2)return usage(ctx.getSource().getSender(),operation);
                            return execute(ctx.getSource().getSender(),operation,parts[0],parts[1]);
                        }));
    }

    private int balance(CommandSender sender) {
        if (!(sender instanceof Player player)) return help(sender);
        OptionalLong amount = ledger.balance(player.getUniqueId());
        if (amount.isEmpty()) {
            return error(sender, "잔액을 불러올 수 없습니다. 서버 관리자에게 문의하세요.");
        }
        sender.sendMessage(WinterEconomy.moneyMessage("잔액 ", amount.getAsLong(), ""));
        sender.sendMessage("명령어 보기 /돈 목록");
        return 1;
    }

    private int help(CommandSender sender) {
        sender.sendMessage("/돈  내 잔액 조회");
        sender.sendMessage("/돈 목록  사용 가능한 명령어 보기");
        sender.sendMessage("/돈 송금 <플레이어> <금액>  플레이어에게 송금");
        if (sender.hasPermission(ADMIN)) {
            sender.sendMessage("/돈 지급 <플레이어> <금액>  관리자 지급");
            sender.sendMessage("/돈 차감 <플레이어> <금액>  관리자 차감");
        }
        return 1;
    }

    private int usage(CommandSender sender, String operation) {
        sender.sendMessage("/돈 " + operation + " <플레이어> <금액>");
        return 1;
    }

    private int execute(CommandSender sender, String operation, String name, String raw) {
        long amount;
        try {
            amount = parseAmount(raw);
        } catch (IllegalArgumentException error) {
            return error(sender, operation.equals("송금") ? INVALID_AMOUNT : "1원 이상의 금액을 입력해 주세요.");
        }
        Target target = target(name);
        if (target == null) {
            return error(sender, "해당 이름의 계좌를 찾을 수 없습니다. 닉네임을 확인해 주세요.");
        }
        if (operation.equals("송금")) {
            if (!(sender instanceof Player player)) {
                return error(sender, "송금은 인게임에서 실행해 주세요.");
            }
            Result result = ledger.transfer(player.getUniqueId(), target.id(), amount);
            if (result != Result.SUCCESS) return failure(sender, result);
            player.sendMessage(WinterEconomy.moneyMessage("송금완료. ", amount, "이 이체되었습니다."));
            Player recipient = Bukkit.getPlayer(target.id());
            if (recipient != null) recipient.sendMessage(WinterEconomy.moneyMessage(Nicknames.name(player) + "님이 ", amount, "을 송금했습니다."));
            return 1;
        }
        if (!sender.hasPermission(ADMIN)) return 0;
        Result result = operation.equals("지급") ? ledger.deposit(target.id(), amount) : ledger.withdraw(target.id(), amount);
        if (result != Result.SUCCESS) return failure(sender, result);
        sender.sendMessage(WinterEconomy.moneyMessage(target.name() + "님에게 ", amount, " " + operation + " 완료."));
        Player player = Bukkit.getPlayer(target.id());
        if (player != null && !player.equals(sender)) {
            player.sendMessage(WinterEconomy.moneyMessage("관리자가 ", amount, "을 " + operation + "했습니다."));
        }
        return 1;
    }

    private int failure(CommandSender sender, Result result) {
        return error(sender, switch (result) {
            case INVALID_AMOUNT -> INVALID_AMOUNT;
            case UNKNOWN_ACCOUNT -> "해당 플레이어의 계좌를 찾을 수 없습니다.";
            case SAME_ACCOUNT -> "자기 자신에게 송금할 수 없습니다.";
            case INSUFFICIENT_FUNDS -> "잔액이 부족합니다.";
            case BALANCE_LIMIT -> "받는 계좌의 잔액 한도를 초과합니다.";
            case SAVE_FAILED -> "잔액 저장에 실패했습니다. 거래가 처리되지 않았습니다.";
            case SUCCESS -> throw new IllegalArgumentException("Expected a failed transaction");
        });
    }

    private int error(CommandSender sender, String message) {
        sender.sendMessage(WinterEconomy.errorMessage(message));
        return 0;
    }

    private Target target(String name) {
        UUID alias = Nicknames.resolve(name);
        if (alias != null) return store.get(alias) == null ? null : new Target(alias,Nicknames.name(alias,name));
        Player online = Bukkit.getOnlinePlayers().stream().filter(player -> player.getName().equalsIgnoreCase(name))
                .findFirst().orElse(null);
        if (online != null) return new Target(online.getUniqueId(), Nicknames.name(online));
        Map.Entry<UUID, Account> stored = store.byName(name);
        return stored == null ? null : new Target(stored.getKey(), Nicknames.name(stored.getKey(),stored.getValue().name()));
    }

    static long parseAmount(String value) {
        String text = value.strip();
        if (!AMOUNT.matcher(text).matches()) throw new IllegalArgumentException(INVALID_AMOUNT);
        long amount = Long.parseLong(text.replace(",", ""));
        if (amount <= 0) throw new IllegalArgumentException(INVALID_AMOUNT);
        return amount;
    }
}
