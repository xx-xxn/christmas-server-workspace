package kr.xmas.wintervillage;

import dev.lone.itemsadder.api.CustomStack;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Material;
import java.util.concurrent.ThreadLocalRandom;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.plugin.java.JavaPlugin;

public final class WinterVillage extends JavaPlugin implements Listener {
    private static final String RETURN = "wintervillage:return_scroll";
    private static final String PROTECTION = "wintervillage:protection_scroll";
    private static final String CRATE = "wintervillage:supply_crate";
    private NamespacedKey pendingRespawn;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        migrateRewards();
        pendingRespawn = new NamespacedKey(this, "protected_respawn");
        getServer().getPluginManager().registerEvents(this, this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register("마을", "마을 스폰 좌표 설정", new BasicCommand() {
                    @Override public String permission() { return "wintervillage.admin"; }

                    @Override
                    public Collection<String> suggest(CommandSourceStack source, String[] args) {
                        if (!source.getSender().hasPermission(permission())) return List.of();
                        if (args.length <= 1) {
                            String prefix = args.length == 0 ? "" : args[0];
                            return List.of("설정", "해제").stream().filter(word -> word.startsWith(prefix)).toList();
                        }
                        if (args.length == 2 && args[0].equals("설정")) {
                            String prefix = args[1].toLowerCase(Locale.ROOT);
                            return MultiverseSpawns.names(WinterVillage.this).stream()
                                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
                        }
                        return List.of();
                    }

                    @Override
                    public void execute(CommandSourceStack source, String[] args) {
                        var sender = source.getSender();
                        if (!sender.hasPermission(permission())) return;
                        if (args.length == 1 && args[0].equals("해제")) {
                            getConfig().set("spawn", null);
                            saveConfig();
                            sender.sendMessage("마을 스폰 지정을 해제했습니다.");
                            return;
                        }
                        if (args.length >= 2 && args[0].equals("설정")) {
                            String input = String.join(" ", List.of(args).subList(1, args.length));
                            String world = MultiverseSpawns.worldName(WinterVillage.this, input);
                            if (world == null) {
                                sender.sendMessage("Multiverse-Core에 등록된 월드 이름이나 별칭을 입력하세요.");
                                return;
                            }
                            getConfig().set("spawn", null);
                            getConfig().set("spawn.multiverse-world", world);
                            saveConfig();
                            sender.sendMessage(world + " 월드의 Multiverse 스폰을 마을 스폰으로 지정했습니다.");
                            return;
                        }
                        sender.sendMessage("/마을 설정 <Multiverse 월드 이름> | /마을 해제");
                    }
                }));
    }

    private void migrateRewards() {
        var config = getConfig();
        boolean hasBottles = config.contains("rewards.experience-bottle", true);
        boolean hasMending = config.contains("rewards.mending-book", true);
        boolean hasFireworks = config.contains("rewards.firework-rocket", true);
        boolean hasElytra = config.contains("rewards.elytra", true);
        if (hasBottles && hasMending && hasFireworks && hasElytra) {
            if (updateDefaultChances()) saveConfig();
            return;
        }
        boolean oldDefaults = !hasBottles && !hasMending
                && config.getDouble("rewards.golden-carrot.chance") == 60
                && config.getDouble("rewards.return-scroll.chance") == 30
                && config.getDouble("rewards.protection-scroll.chance") == 10;
        boolean previousDefaults = hasBottles && hasMending
                && config.getDouble("rewards.golden-carrot.chance") == 54
                && config.getDouble("rewards.return-scroll.chance") == 25.5
                && config.getDouble("rewards.protection-scroll.chance") == 10
                && config.getDouble("rewards.experience-bottle.chance") == 10
                && config.getDouble("rewards.mending-book.chance") == .5;
        boolean upgrade = !hasFireworks && !hasElytra && (oldDefaults || previousDefaults);
        if (upgrade) {
            config.set("rewards.golden-carrot.chance", 39);
            config.set("rewards.return-scroll.chance", 25.5);
            config.set("rewards.experience-bottle.chance", 8);
        }
        if (!hasBottles) {
            if (!upgrade) config.set("rewards.experience-bottle.chance", 0);
            config.set("rewards.experience-bottle.count", 3);
        }
        if (!hasMending) {
            config.set("rewards.mending-book.chance", upgrade ? .5 : 0);
            config.set("rewards.mending-book.count", 1);
        }
        if (!hasFireworks) {
            config.set("rewards.firework-rocket.chance", upgrade ? 15 : 0);
            config.set("rewards.firework-rocket.count", 5);
            config.set("rewards.firework-rocket.flight-duration", 3);
        }
        if (!hasElytra) {
            config.set("rewards.elytra.chance", upgrade ? 2 : 0);
            config.set("rewards.elytra.count", 1);
        }
        if (!upgrade && (!hasFireworks || !hasElytra)) {
            getLogger().info("기존 보상 확률을 유지했습니다. config.yml에서 새 보상의 확률과 합계 100%를 확인하세요.");
        }
        updateDefaultChances();
        saveConfig();
    }

    private boolean updateDefaultChances() {
        var config = getConfig();
        var previousChances = java.util.Map.of(
                "golden-carrot", 39.0, "return-scroll", 25.5, "protection-scroll", 10.0,
                "experience-bottle", 8.0, "mending-book", 0.5, "firework-rocket", 15.0, "elytra", 2.0);
        for (var reward : previousChances.entrySet()) {
            String path = "rewards." + reward.getKey() + ".chance";
            if (!config.contains(path, true) || config.getDouble(path) != reward.getValue()) return false;
        }
        var defaults = java.util.Objects.requireNonNull(config.getDefaults());
        for (String reward : previousChances.keySet()) {
            String path = "rewards." + reward + ".chance";
            config.set(path, defaults.get(path));
        }
        return true;
    }

    private Location spawn() {
        String multiverse = getConfig().getString("spawn.multiverse-world");
        if (multiverse != null) return validSpawn(MultiverseSpawns.spawn(this, multiverse));
        String worldName = getConfig().getString("spawn.world");
        World world = worldName == null ? null : getServer().getWorld(worldName);
        if (world == null) return null;
        Location location = new Location(world, getConfig().getDouble("spawn.x"), getConfig().getDouble("spawn.y"),
                getConfig().getDouble("spawn.z"), (float) getConfig().getDouble("spawn.yaw"),
                (float) getConfig().getDouble("spawn.pitch"));
        return validSpawn(location);
    }

    private Location validSpawn(Location location) {
        if (location == null || location.getWorld() == null) return null;
        World world = location.getWorld();
        return Double.isFinite(location.getX()) && Double.isFinite(location.getY()) && Double.isFinite(location.getZ())
                && Float.isFinite(location.getYaw()) && Float.isFinite(location.getPitch())
                && location.getBlockY() >= world.getMinHeight() && location.getBlockY() < world.getMaxHeight() ? location : null;
    }

    private static boolean matches(ItemStack stack, String id) {
        if (stack == null || stack.isEmpty()) return false;
        CustomStack custom = CustomStack.byItemStack(stack);
        return custom != null && id.equals(custom.getNamespacedID());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void use(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.isCancelled()) return;
        Player player = event.getPlayer();
        if (matches(event.getItem(), CRATE)) {
            event.setCancelled(true);
            openCrate(player);
            return;
        }
        if (!matches(event.getItem(), RETURN)) return;
        event.setCancelled(true);
        Location destination = spawn();
        if (destination == null) {
            player.sendMessage("마을 스폰을 사용할 수 없습니다.");
            return;
        }
        var hand = player.getInventory().getItemInMainHand();
        if (!matches(hand, RETURN)) return;
        var refund = hand.asOne();
        player.getInventory().setItemInMainHand(hand.getAmount() == 1 ? null : hand.clone().subtract());
        boolean moved = false;
        try {
            moved = player.teleport(destination, TeleportCause.PLUGIN);
        } finally {
            if (!moved) {
                player.getInventory().addItem(refund).values().forEach(item ->
                        player.getWorld().dropItemNaturally(player.getLocation(), item));
            }
        }
        player.sendMessage(moved ? "마을로 귀환했습니다." : "마을로 이동하지 못했습니다.");
    }
    private void openCrate(Player player) {
        var inventory = player.getInventory();
        int held = inventory.getHeldItemSlot();
        ItemStack[] slots = inventory.getStorageContents();
        if (!matches(slots[held], CRATE)) return;
        String[] entries = {"golden-carrot", "return-scroll", "protection-scroll", "experience-bottle", "mending-book", "firework-rocket", "elytra"};
        double[] chances = new double[entries.length];
        int[] counts = new int[entries.length];
        double total = 0;
        for (int index = 0; index < entries.length; index++) {
            String path = "rewards." + entries[index];
            chances[index] = getConfig().getDouble(path + ".chance");
            counts[index] = getConfig().getInt(path + ".count");
            if (!Double.isFinite(chances[index]) || chances[index] < 0 || counts[index] < 1 || counts[index] > 64) {
                player.sendMessage("보급 상자 보상 설정을 확인해 주세요.");
                return;
            }
            total += chances[index];
        }
        if (Math.abs(total - 100) > 0.000001) {
            player.sendMessage("보급 상자의 보상 확률 합계가 100%여야 합니다.");
            return;
        }
        int flight = getConfig().getInt("rewards.firework-rocket.flight-duration", 3);
        if (chances[5] > 0 && (flight < 1 || flight > 3)) {
            player.sendMessage("폭죽 비행 시간은 1~3으로 설정해 주세요.");
            return;
        }
        var returnScroll = CustomStack.getInstance(RETURN);
        var protectionScroll = CustomStack.getInstance(PROTECTION);
        if ((chances[1] > 0 && returnScroll == null) || (chances[2] > 0 && protectionScroll == null)) {
            player.sendMessage("보급 상자의 보상 아이템을 불러오지 못했습니다.");
            return;
        }
        // Ensure every possible reward can fit before rolling. Failed openings cannot reroll for free.
        for (int index = 0; index < entries.length; index++) {
            if (chances[index] == 0) continue;
            ItemStack reward = reward(index, returnScroll, protectionScroll, flight);
            if (withReward(slots, held, reward, counts[index], inventory.getMaxStackSize()) == null) {
                player.sendMessage("보상을 받을 인벤토리 공간을 확보해 주세요.");
                return;
            }
        }
        double roll = ThreadLocalRandom.current().nextDouble(total);
        int selected = 0;
        while (selected < chances.length - 1 && roll >= chances[selected]) {
            roll -= chances[selected++];
        }
        ItemStack reward = reward(selected, returnScroll, protectionScroll, flight);
        ItemStack[] updated = withReward(slots, held, reward, counts[selected], inventory.getMaxStackSize());
        if (updated == null) return;
        inventory.setStorageContents(updated);
        String[] names = {"황금 당근", "마을 귀환권", "인벤토리 보호권", "경험치 병", "수선 책", "비행 시간 " + flight + " 폭죽", "겉날개"};
        player.sendMessage("겨울 보급 상자에서 " + names[selected] + " " + counts[selected] + "개를 얻었습니다.");
    }

    private static ItemStack reward(int index, CustomStack returnScroll, CustomStack protectionScroll, int flight) {
        return switch (index) {
            case 0 -> new ItemStack(Material.GOLDEN_CARROT);
            case 1 -> returnScroll.getItemStack();
            case 2 -> protectionScroll.getItemStack();
            case 3 -> new ItemStack(Material.EXPERIENCE_BOTTLE);
            case 4 -> {
                ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
                book.editMeta(EnchantmentStorageMeta.class, meta -> meta.addStoredEnchant(Enchantment.MENDING, 1, false));
                yield book;
            }
            case 5 -> {
                ItemStack rocket = new ItemStack(Material.FIREWORK_ROCKET);
                rocket.editMeta(FireworkMeta.class, meta -> meta.setPower(flight));
                yield rocket;
            }
            case 6 -> new ItemStack(Material.ELYTRA);
            default -> throw new IllegalArgumentException("알 수 없는 보상");
        };
    }

    private static ItemStack[] withReward(ItemStack[] original, int held, ItemStack reward, int amount, int maximum) {
        ItemStack[] slots = new ItemStack[original.length];
        for (int i = 0; i < slots.length; i++) {
            if (original[i] != null && !original[i].isEmpty()) slots[i] = original[i].clone();
        }
        if (slots[held].getAmount() == 1) slots[held] = null;
        else slots[held].subtract();
        int max = Math.min(maximum, reward.getMaxStackSize());
        for (ItemStack stack : slots) {
            if (stack == null || !stack.isSimilar(reward)) continue;
            int added = Math.min(amount, Math.max(0, max - stack.getAmount()));
            stack.add(added);
            amount -= added;
            if (amount == 0) return slots;
        }
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null) continue;
            int added = Math.min(amount, max);
            slots[i] = reward.asQuantity(added);
            amount -= added;
            if (amount == 0) return slots;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protect(PlayerDeathEvent event) {
        if (spawn() == null) return;
        Player player = event.getEntity();
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (!matches(item, PROTECTION)) continue;
            if (item.getAmount() == 1) inventory.clear(slot);
            else inventory.setItem(slot, item.clone().subtract());
            event.setKeepInventory(true);
            event.getDrops().clear();
            event.getItemsToKeep().clear();
            event.setKeepLevel(true);
            event.setShouldDropExperience(false);
            event.setDroppedExp(0);
            player.getPersistentDataContainer().set(pendingRespawn, PersistentDataType.BYTE, (byte) 1);
            return;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void respawn(PlayerRespawnEvent event) {
        if (event.getRespawnReason() != PlayerRespawnEvent.RespawnReason.DEATH) return;
        var data = event.getPlayer().getPersistentDataContainer();
        if (!data.has(pendingRespawn, PersistentDataType.BYTE)) return;
        data.remove(pendingRespawn);
        Location destination = spawn();
        if (destination != null) event.setRespawnLocation(destination);
    }

}
