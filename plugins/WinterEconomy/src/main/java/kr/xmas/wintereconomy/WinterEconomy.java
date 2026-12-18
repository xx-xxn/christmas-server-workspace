package kr.xmas.wintereconomy;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.logging.Level;
import kr.xmas.wintereconomy.api.Economy;
import kr.xmas.wintereconomy.api.ArcadeEconomy;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

public final class WinterEconomy extends JavaPlugin implements Listener {
    private record Hud(Scoreboard previous, Scoreboard board, Score line) {}

    private final Map<UUID, Hud> displays = new HashMap<>();
    private Ledger ledger;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Object starting = getConfig().get("starting-balance");
        if (!(starting instanceof Integer || starting instanceof Long) || ((Number) starting).longValue() < 0) {
            getLogger().severe("starting-balance는 0 이상의 원 단위 금액이어야 합니다.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        AccountStore store = new AccountStore(getDataFolder().toPath().resolve("balances.yml"));
        try {
            store.load();
        } catch (IOException | InvalidConfigurationException | IllegalArgumentException error) {
            getLogger().log(Level.SEVERE, "저장된 계좌를 불러오지 못했습니다.", error);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        ledger = new Ledger(store, ((Number) starting).longValue(), this::refresh, getLogger());
        getServer().getServicesManager().register(Economy.class, ledger, this, ServicePriority.Normal);
        getServer().getServicesManager().register(ArcadeEconomy.class, ledger, this, ServicePriority.Normal);
        getServer().getPluginManager().registerEvents(this, this);
        MoneyCommands commands = new MoneyCommands(this, store, ledger);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> commands.register(event.registrar()));
        getServer().getOnlinePlayers().forEach(this::preparePlayer);
    }

    @Override
    public void onDisable() {
        getServer().getServicesManager().unregisterAll(this);
        getServer().getOnlinePlayers().forEach(this::removeHud);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void joined(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        getServer().getScheduler().runTask(this, () -> {
            if (player.isOnline()) preparePlayer(player);
        });
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        removeHud(event.getPlayer());
    }

    private void preparePlayer(Player player) {
        if (!ledger.ensureAccount(player.getUniqueId(), player.getName())) {
            player.sendMessage(errorMessage("계좌 설정을 저장하지 못했습니다. 서버 관리자에게 문의하세요."));
            return;
        }
        if (displays.containsKey(player.getUniqueId())) return;
        Scoreboard previous = player.getScoreboard();
        // Preserve an existing sidebar and other plugins' teams/objectives.
        if (!previous.getObjectives().isEmpty() || !previous.getTeams().isEmpty()) return;
        Scoreboard board = getServer().getScoreboardManager().getNewScoreboard();
        Objective objective = board.registerNewObjective("winter_money", Criteria.DUMMY,
                Component.text("겨울 서버", NamedTextColor.AQUA));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.numberFormat(NumberFormat.blank());
        Score line = objective.getScore("winter-balance");
        line.setScore(1);
        displays.put(player.getUniqueId(), new Hud(previous, board, line));
        render(player.getUniqueId());
        player.setScoreboard(board);
    }

    private void refresh(UUID id) {
        Hud hud = displays.get(id);
        Player player = Bukkit.getPlayer(id);
        if (hud != null && player != null && player.getScoreboard().equals(hud.board())) render(id);
    }

    private void render(UUID id) {
        OptionalLong amount = ledger.balance(id);
        if (amount.isEmpty()) return;
        displays.get(id).line().customName(moneyMessage("잔액 ", amount.getAsLong(), ""));
    }

    private void removeHud(Player player) {
        Hud hud = displays.remove(player.getUniqueId());
        if (hud != null && player.getScoreboard().equals(hud.board())) player.setScoreboard(hud.previous());
    }

    static Component moneyMessage(String prefix, long amount, String suffix) {
        return Component.text(prefix, NamedTextColor.WHITE)
                .append(Component.text(format(amount), NamedTextColor.GREEN))
                .append(Component.text(suffix, NamedTextColor.WHITE));
    }

    static Component errorMessage(String message) {
        return Component.text("[오류]", NamedTextColor.RED)
                .append(Component.text(" " + message, NamedTextColor.WHITE));
    }

    static String format(long amount) {
        return String.format(Locale.KOREA, "%,d원", amount);
    }
}
