package kr.xmas.roulette;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import kr.xmas.wintereconomy.api.ArcadeEconomy;
import kr.xmas.wintereconomy.api.Economy;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

public final class WinterRoulette extends JavaPlugin implements Listener {
    private enum Choice {
        RED("빨강", 2, NamedTextColor.RED), BLACK("검정", 2, NamedTextColor.GRAY),
        GOLD("금색", 36, NamedTextColor.GOLD);
        final String label;
        final int multiplier;
        final NamedTextColor color;
        Choice(String label, int multiplier, NamedTextColor color) {
            this.label = label;
            this.multiplier = multiplier;
            this.color = color;
        }
        static Choice at(int pocket) {
            return pocket == 0 ? GOLD : pocket % 2 == 1 ? RED : BLACK;
        }
    }

    private record Token(UUID id, long amount) {}
    private static final int POCKETS = 37;
    private static final double TURN = Math.PI * 2;
    private final Map<UUID, Object> screens = new HashMap<>();
    private final Set<UUID> busyMachines = new HashSet<>();
    private final Set<UUID> busyPlayers = new HashSet<>();
    private NamespacedKey kind, parts, tokenId, value, last;
    private Economy economy;
    private ArcadeEconomy arcade;
    private long minimum, maximum;
    private int maxOutstanding;

    @Override public void onEnable() {
        kind = new NamespacedKey(this, "machine");
        parts = new NamespacedKey(this, "parts");
        tokenId = new NamespacedKey(this, "token");
        value = new NamespacedKey(this, "value");
        last = new NamespacedKey(this, "last");
        economy = Bukkit.getServicesManager().load(Economy.class);
        arcade = Bukkit.getServicesManager().load(ArcadeEconomy.class);
        if (economy == null || arcade == null) {
            getLogger().severe("WinterEconomy 1.0.3 이상이 필요합니다.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        saveDefaultConfig();
        minimum = Math.clamp(getConfig().getLong("token.minimum", 100), 1L, 1_000_000_000L);
        maximum = Math.clamp(getConfig().getLong("token.maximum", 1_000_000), minimum, 1_000_000_000L);
        maxOutstanding = Math.clamp(getConfig().getInt("token.maximum-outstanding", 64), 1, 256);
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (args.length == 1 && args[0].equals("토큰복구")) {
            recover(player);
        } else if (args.length == 1 && args[0].equals("결과")) {
            String result = player.getPersistentDataContainer().get(last, PersistentDataType.STRING);
            player.sendMessage(result == null ? "최근 룰렛 결과가 없습니다." : result);
        } else if (player.hasPermission("winterroulette.admin") && args.length == 2 && args[0].equals("설치")) {
            if (args[1].equals("발급기") || args[1].equals("기계")) install(player, args[1].equals("발급기"));
        } else if (player.hasPermission("winterroulette.admin") && args.length == 1 && args[0].equals("제거")) {
            remove(player);
        } else {
            player.sendMessage("토큰 발급기나 룰렛 기계를 우클릭하세요. /룰렛 결과 · /룰렛 토큰복구");
            if (player.hasPermission("winterroulette.admin")) player.sendMessage("/룰렛 설치 <발급기|기계> · /룰렛 제거");
        }
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean admin = sender.hasPermission("winterroulette.admin");
        if (args.length == 1) {
            return (admin ? List.of("토큰복구", "결과", "설치", "제거") : List.of("토큰복구", "결과"))
                .stream().filter(option -> option.startsWith(args[0])).toList();
        }
        if (admin && args.length == 2 && args[0].equals("설치")) {
            return List.of("발급기", "기계").stream().filter(option -> option.startsWith(args[1])).toList();
        }
        return List.of();
    }

    private void install(Player player, boolean issuer) {
        Block base = player.getTargetBlockExact(6, FluidCollisionMode.NEVER);
        if (base == null || !base.getType().isSolid()
                || base.getY() + 2 >= base.getWorld().getMaxHeight()
                || !base.getRelative(0, 1, 0).isEmpty() || !base.getRelative(0, 2, 0).isEmpty()) {
            player.sendMessage("위 두 칸이 비어 있는 받침 블록을 바라봐 주세요.");
            return;
        }
        Location foot = base.getLocation().add(.5, 1, .5);
        World world = base.getWorld();
        if (!base.getChunk().isEntitiesLoaded() || !world.getNearbyEntities(foot.clone().add(0, 1, 0),
                .45, 1, .45, entity -> entity instanceof Interaction && isMachine(entity)).isEmpty()) {
            player.sendMessage("이미 기계가 있거나 청크가 로드 중입니다.");
            return;
        }

        float yaw = Location.normalizeYaw(Math.round(player.getLocation().getYaw() / 90f) * 90f + 180f);
        double radians = Math.toRadians(yaw);
        Location body = foot.clone().add(0, 1, 0);
        body.setYaw(yaw);
        ItemDisplay cabinet = display(body, issuer ? "issuer" : "cabinet", 1f, 2f);
        var ids = new ArrayList<String>();
        ids.add(cabinet.getUniqueId().toString());
        if (!issuer) {
            Location face = foot.clone().add(-Math.sin(radians) * .445, 1.1875, Math.cos(radians) * .445);
            face.setYaw(yaw);
            ItemDisplay wheel = display(face, "wheel", 1f, 1f);
            ids.add(wheel.getUniqueId().toString());
        }
        world.spawn(foot, Interaction.class, machine -> {
            machine.setPersistent(true);
            machine.setInteractionWidth(1f);
            machine.setInteractionHeight(2f);
            machine.getPersistentDataContainer().set(kind, PersistentDataType.STRING, issuer ? "issuer" : "wheel");
            machine.getPersistentDataContainer().set(parts, PersistentDataType.STRING, String.join(",", ids));
        });
        player.sendMessage(issuer ? "토큰 발급기를 설치했습니다." : "룰렛 기계를 설치했습니다.");
    }

    private ItemDisplay display(Location location, String model, float width, float height) {
        return location.getWorld().spawn(location, ItemDisplay.class, entity -> {
            entity.setPersistent(true);
            entity.setItemStack(model(model));
            entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            entity.setDisplayWidth(width);
            entity.setDisplayHeight(height);
        });
    }

    private void remove(Player player) {
        var trace = player.getWorld().rayTraceEntities(player.getEyeLocation(),
            player.getEyeLocation().getDirection(), 6, entity -> entity instanceof Interaction && isMachine(entity));
        if (trace == null || trace.getHitEntity() == null) {
            player.sendMessage("제거할 기계를 바라봐 주세요.");
            return;
        }
        Entity machine = trace.getHitEntity();
        if (busyMachines.contains(machine.getUniqueId())) {
            player.sendMessage("회전이 끝난 뒤 제거할 수 있습니다.");
            return;
        }
        for (UUID part : partIds(machine)) {
            Entity entity = machine.getWorld().getEntity(part);
            if (entity instanceof ItemDisplay) entity.remove();
        }
        machine.remove();
        player.sendMessage("기계를 제거했습니다.");
    }

    private boolean isMachine(Entity entity) {
        return entity.getPersistentDataContainer().has(kind, PersistentDataType.STRING);
    }

    private List<UUID> partIds(Entity machine) {
        String data = machine.getPersistentDataContainer().get(parts, PersistentDataType.STRING);
        if (data == null) return List.of();
        return Arrays.stream(data.split(",")).map(UUID::fromString).toList();
    }

    private ItemDisplay wheel(Entity machine) {
        List<UUID> ids = partIds(machine);
        return ids.size() == 2 && machine.getWorld().getEntity(ids.get(1)) instanceof ItemDisplay display ? display : null;
    }

    private ItemStack model(String id) {
        ItemStack stack = new ItemStack(Material.PAPER);
        stack.editMeta(meta -> meta.setItemModel(new NamespacedKey(this, id)));
        return stack;
    }

    private ItemStack tokenStack(Token token) {
        ItemStack stack = model("token");
        stack.editMeta(meta -> {
            meta.displayName(Component.text("눈꽃 토큰 · " + won(token.amount), NamedTextColor.GOLD));
            meta.lore(List.of(Component.text("발급자 본인이 룰렛에서 사용할 수 있습니다.")));
            meta.getPersistentDataContainer().set(tokenId, PersistentDataType.STRING, token.id.toString());
            meta.getPersistentDataContainer().set(value, PersistentDataType.LONG, token.amount);
        });
        return stack;
    }

    private Token token(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        var data = stack.getItemMeta().getPersistentDataContainer();
        String id = data.get(tokenId, PersistentDataType.STRING);
        Long amount = data.get(value, PersistentDataType.LONG);
        if (id == null || amount == null || amount < 1 || amount > 1_000_000_000L) return null;
        try { return new Token(UUID.fromString(id), amount); }
        catch (IllegalArgumentException ignored) { return null; }
    }

    private void recover(Player player) {
        Set<UUID> held = new HashSet<>();
        for (ItemStack item : player.getInventory().getContents()) {
            Token token = token(item);
            if (token != null) held.add(token.id);
        }
        int restored = 0;
        for (var entry : arcade.outstanding(player.getUniqueId()).entrySet()) {
            if (held.contains(entry.getKey())) continue;
            int slot = player.getInventory().firstEmpty();
            if (slot < 0) break;
            player.getInventory().setItem(slot, tokenStack(new Token(entry.getKey(), entry.getValue())));
            restored++;
        }
        player.sendMessage("복구한 미사용 토큰 " + restored + "장");
    }

    @EventHandler(ignoreCancelled = true) public void interact(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Interaction machine) || !isMachine(machine)) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        if ("issuer".equals(machine.getPersistentDataContainer().get(kind, PersistentDataType.STRING))) {
            issuer(player, machine);
        } else if (busyMachines.contains(machine.getUniqueId())) {
            player.sendMessage("룰렛이 회전 중입니다.");
        } else {
            Token token = token(player.getInventory().getItemInMainHand());
            if (token == null || !Objects.equals(arcade.outstanding(player.getUniqueId()).get(token.id), token.amount)) {
                player.sendMessage("본인이 발급받은 미사용 눈꽃 토큰을 주 손에 들어 주세요.");
                return;
            }
            betting(player, machine, token, null);
        }
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        screens.remove(event.getPlayer().getUniqueId());
    }

    private boolean nearby(Player player, Entity machine) {
        return machine.isValid() && player.getWorld().equals(machine.getWorld())
            && player.getLocation().distanceSquared(machine.getLocation()) <= 36;
    }

    private void issuer(Player player, Entity machine) {
        var screen = new Object();
        screens.put(player.getUniqueId(), screen);
        var balance = economy.balance(player.getUniqueId());
        if (balance.isEmpty()) {
            player.sendMessage("잔액 계정을 확인할 수 없습니다.");
            screens.remove(player.getUniqueId());
            return;
        }
        var input = DialogInput.text("amount", Component.text("발급 금액 (" + won(minimum) + " ~ " + won(maximum) + ")"))
            .maxLength(10).build();
        var confirm = ActionButton.create(Component.text("발급", NamedTextColor.GREEN), null, 100,
            DialogAction.customClick((response, audience) -> {
                if (audience instanceof Player sender && sender.getUniqueId().equals(player.getUniqueId())) {
                    String raw = response.getText("amount");
                    Bukkit.getScheduler().runTask(this, () -> {
                        if (!screens.remove(player.getUniqueId(), screen) || !player.isOnline() || !nearby(player, machine)) return;
                        issue(player, raw);
                    });
                }
            }, options()));
        var base = DialogBase.builder(Component.text("❄ 토큰 발급", NamedTextColor.AQUA))
            .body(List.of(DialogBody.plainMessage(Component.text("잔액 " + won(balance.getAsLong()), NamedTextColor.GOLD))))
            .inputs(List.of(input)).pause(false).build();
        player.showDialog(Dialog.create(builder -> builder.empty().base(base)
            .type(DialogType.multiAction(List.of(confirm), cancel(player, screen), 1))));
    }

    private void issue(Player player, String raw) {
        long amount;
        try { amount = Long.parseLong(raw == null ? "" : raw.strip()); }
        catch (NumberFormatException ignored) { amount = 0; }
        if (amount < minimum || amount > maximum) {
            player.sendMessage(won(minimum) + "부터 " + won(maximum) + "까지 입력할 수 있습니다.");
            return;
        }
        int empty = player.getInventory().firstEmpty();
        if (empty < 0 || arcade.outstanding(player.getUniqueId()).size() >= maxOutstanding) {
            player.sendMessage("인벤토리 빈칸 또는 미사용 토큰 한도를 확인해 주세요.");
            return;
        }
        Token token = new Token(UUID.randomUUID(), amount);
        if (arcade.issue(player.getUniqueId(), token.id, amount) != Economy.Result.SUCCESS) {
            player.sendMessage("토큰 발급에 실패했습니다. 잔액을 확인해 주세요.");
            return;
        }
        player.getInventory().setItem(empty, tokenStack(token));
        player.closeDialog();
        player.sendMessage(won(amount) + " 눈꽃 토큰을 발급했습니다.");
    }

    private void betting(Player player, Entity machine, Token token, Choice selected) {
        var screen = new Object();
        screens.put(player.getUniqueId(), screen);
        List<ActionButton> buttons = new ArrayList<>();
        for (Choice option : Choice.values()) {
            buttons.add(button(player, screen, Component.text((selected == option ? "✓ " : "") + option.label
                + " ×" + option.multiplier, option.color), p -> {
                    if (nearby(p, machine)) betting(p, machine, token, option);
                }));
        }
        if (selected != null) {
            buttons.add(button(player, screen, Component.text("회전", NamedTextColor.GREEN), p -> {
                screens.remove(p.getUniqueId(), screen);
                spin(p, machine, token, selected);
            }));
        }
        var base = DialogBase.builder(Component.text("❄ 겨울 룰렛", NamedTextColor.AQUA))
            .body(List.of(DialogBody.plainMessage(Component.text("\ue001").font(Key.key("winterroulette:arcade"))),
                DialogBody.plainMessage(Component.text("토큰 " + won(token.amount)
                    + (selected == null ? " · 색상을 선택하세요" : " · 선택 " + selected.label), NamedTextColor.GOLD))))
            .pause(false).build();
        player.showDialog(Dialog.create(builder -> builder.empty().base(base)
            .type(DialogType.multiAction(buttons, cancel(player, screen), 3))));
    }

    private void spin(Player player, Entity machine, Token expected, Choice choice) {
        UUID playerId = player.getUniqueId();
        UUID machineId = machine.getUniqueId();
        ItemStack held = player.getInventory().getItemInMainHand();
        ItemDisplay wheel = wheel(machine);
        if (!nearby(player, machine) || !expected.equals(token(held)) || wheel == null
                || busyMachines.contains(machineId) || busyPlayers.contains(playerId)) {
            player.sendMessage("기계 가까이에서 해당 토큰을 든 채 다시 시도해 주세요.");
            return;
        }
        int pocket = ThreadLocalRandom.current().nextInt(POCKETS);
        Choice winner = Choice.at(pocket);
        long payout = choice == winner ? expected.amount * choice.multiplier : 0;
        if (arcade.redeem(playerId, expected.id, expected.amount, payout) != Economy.Result.SUCCESS) {
            player.sendMessage("이미 사용한 토큰이거나 정산에 실패했습니다.");
            return;
        }
        player.getInventory().setItemInMainHand(held.clone().subtract());
        busyMachines.add(machineId);
        busyPlayers.add(playerId);
        player.closeDialog();
        String result = "룰렛 결과 " + winner.label + " · 지급 " + won(payout)
            + " · 잔액 " + won(economy.balance(playerId).orElse(0));
        player.getPersistentDataContainer().set(last, PersistentDataType.STRING, result);
        var rotation = wheel.getTransformation().getLeftRotation();
        double start = 2 * Math.atan2(rotation.z, rotation.w);
        double target = TURN * pocket / POCKETS;
        double distance = ((target - start) % TURN + TURN) % TURN + TURN;
        animate(wheel, 0, start, distance, () -> {
            busyMachines.remove(machineId);
            busyPlayers.remove(playerId);
            if (player.isOnline()) player.sendMessage(Component.text(result, winner.color));
        });
    }

    private void animate(ItemDisplay wheel, int step, double start, double distance, Runnable done) {
        final int frames = 14;
        if (!wheel.isValid() || step > frames) {
            done.run();
            return;
        }
        double progress = (double) step / frames;
        double eased = 1 - (1 - progress) * (1 - progress);
        double angle = start + distance * eased;
        wheel.setTransformation(new Transformation(new Vector3f(),
            new Quaternionf().rotationZ((float) angle), new Vector3f(1), new Quaternionf()));
        wheel.setInterpolationDuration(3);
        wheel.setInterpolationDelay(0);
        Bukkit.getScheduler().runTaskLater(this, () -> animate(wheel, step + 1, start, distance, done), 3);
    }

    private static ClickCallback.Options options() {
        return ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(2)).build();
    }

    private ActionButton cancel(Player player, Object screen) {
        return button(player, screen, Component.text("닫기"), p -> {
            screens.remove(p.getUniqueId(), screen);
            p.closeDialog();
        });
    }

    private ActionButton button(Player viewer, Object screen, Component label, Consumer<Player> action) {
        return ActionButton.create(label, null, 90, DialogAction.customClick((response, audience) -> {
            if (audience instanceof Player player && viewer.getUniqueId().equals(player.getUniqueId())) {
                Bukkit.getScheduler().runTask(this, () -> {
                    if (player.isOnline() && screens.get(player.getUniqueId()) == screen) action.accept(player);
                });
            }
        }, options()));
    }

    private static String won(long value) {
        return String.format(Locale.ROOT, "%,d원", value);
    }
}
