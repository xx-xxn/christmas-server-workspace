package kr.xmas.wintertpa;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.plugin.java.JavaPlugin;

public final class WinterTPA extends JavaPlugin implements Listener {
    private record Request(UUID sender, UUID recipient, long expires) {
        boolean expired() { return System.nanoTime() - expires >= 0; }
    }

    private final Map<UUID, Request> requests = new LinkedHashMap<>();

    @Override
    public void onEnable() {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register("tpa", "플레이어에게 이동 요청", new TpaCommand("tpa"));
            event.registrar().register("수락", "이동 요청 수락", new TpaCommand("수락"));
            event.registrar().register("거절", "이동 요청 거절", new TpaCommand("거절"));
        });
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, () -> requests.values().removeIf(Request::expired), 20, 20);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        requests.values().removeIf(request -> request.sender().equals(player) || request.recipient().equals(player));
    }

    private final class TpaCommand implements BasicCommand {
        private final String action;
        TpaCommand(String action) { this.action = action; }

        @Override
        public void execute(CommandSourceStack source, String[] args) {
            if (!(source.getSender() instanceof Player player)) return;
            if (action.equals("tpa")) {
                if (args.length != 1) {
                    player.sendMessage("/tpa <플레이어>");
                    return;
                }
                UUID target = Nicknames.resolve(args[0]);
                send(player, target == null ? Bukkit.getPlayerExact(args[0]) : Bukkit.getPlayer(target));
            } else if (args.length <= 1) {
                reply(player, args.length == 1 ? args[0] : null, action.equals("수락"));
            }
        }

        @Override
        public Collection<String> suggest(CommandSourceStack source, String[] args) {
            if (!action.equals("tpa") || args.length > 1 || !(source.getSender() instanceof Player player)) return List.of();
            String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().filter(other -> !other.equals(player) && player.canSee(other))
                    .map(Nicknames::name).filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).sorted().toList();
        }
    }

    private void send(Player sender, Player recipient) {
        if (recipient == null || recipient.equals(sender) || !sender.canSee(recipient)) {
            sender.sendMessage("이동 요청을 보낼 수 있는 플레이어를 입력하세요.");
            return;
        }
        UUID from = sender.getUniqueId(), to = recipient.getUniqueId();
        if (requests.values().stream().anyMatch(r -> r.sender().equals(from) && r.recipient().equals(to) && !r.expired())) {
            sender.sendMessage("이 플레이어에게 이미 보낸 요청이 있습니다.");
            return;
        }
        UUID id = UUID.randomUUID();
        requests.put(id, new Request(from, to, System.nanoTime() + 60_000_000_000L));
        recipient.sendMessage(Component.text(Nicknames.name(sender) + "님에게서 TPA 요청이 왔습니다. ")
                .append(Component.text("[수락]", NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/수락 " + id)))
                .append(Component.space())
                .append(Component.text("[거절]", NamedTextColor.RED).clickEvent(ClickEvent.runCommand("/거절 " + id))));
        sender.sendMessage(Nicknames.name(recipient) + "님에게 이동 요청을 보냈습니다.");
    }

    private void reply(Player recipient, String token, boolean accept) {
        UUID to = recipient.getUniqueId();
        UUID id = null;
        if (token == null) {
            for (var entry : requests.entrySet()) {
                if (entry.getValue().recipient().equals(to) && !entry.getValue().expired()) id = entry.getKey();
            }
        } else {
            try { id = UUID.fromString(token); }
            catch (IllegalArgumentException ignored) { }
        }
        Request request = id == null ? null : requests.get(id);
        if (request == null || request.expired() || !request.recipient().equals(to)) {
            recipient.sendMessage("처리할 TPA 요청이 없습니다.");
            return;
        }
        requests.remove(id);
        Player sender = Bukkit.getPlayer(request.sender());
        if (sender == null) {
            recipient.sendMessage("요청을 보낸 플레이어가 접속 중이 아닙니다.");
            return;
        }
        if (!accept) {
            sender.sendMessage(Nicknames.name(recipient) + "님이 이동 요청을 거절했습니다.");
            recipient.sendMessage("TPA 요청을 거절했습니다.");
            return;
        }
        sender.teleportAsync(recipient.getLocation(), TeleportCause.PLUGIN).whenComplete((success, error) ->
                Bukkit.getScheduler().runTask(this, () -> {
                    boolean moved = error == null && Boolean.TRUE.equals(success);
                    if (sender.isOnline()) sender.sendMessage(moved ? Nicknames.name(recipient) + "님에게 이동했습니다." : "이동에 실패했습니다.");
                    if (recipient.isOnline()) recipient.sendMessage(moved ? "TPA 요청을 수락했습니다." : "TPA 이동에 실패했습니다.");
                }));
    }
}
