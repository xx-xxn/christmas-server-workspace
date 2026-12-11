package kr.xmas.wintervillage;

import dev.lone.itemsadder.api.CustomStack;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Material;
import java.util.concurrent.ThreadLocalRandom;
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
import org.bukkit.plugin.java.JavaPlugin;

public final class WinterVillage extends JavaPlugin implements Listener {
    private static final String RETURN = "wintervillage:return_scroll";
    private static final String PROTECTION = "wintervillage:protection_scroll";
    private static final String CRATE = "wintervillage:supply_crate";
    private NamespacedKey pendingRespawn;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        pendingRespawn = new NamespacedKey(this, "protected_respawn");
        getServer().getPluginManager().registerEvents(this, this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register("마을", "마을 스폰 좌표 설정", new BasicCommand() {
                    @Override public String permission() { return "wintervillage.admin"; }

                    @Override
                    public void execute(CommandSourceStack source, String[] args) {
                        if (!(source.getSender() instanceof Player player) || !player.hasPermission(permission())) return;
                        if (args.length != 1 || !args[0].equals("설정")) {
                            player.sendMessage("/마을 설정");
                            return;
                        }
                        Location location = player.getLocation();
                        getConfig().set("spawn.world", location.getWorld().getName());
                        getConfig().set("spawn.x", location.getX());
                        getConfig().set("spawn.y", location.getY());
                        getConfig().set("spawn.z", location.getZ());
                        getConfig().set("spawn.yaw", location.getYaw());
                        getConfig().set("spawn.pitch", location.getPitch());
                        saveConfig();
                        player.sendMessage("현재 위치를 마을 스폰으로 설정했습니다.");
                    }
                }));
    }

    private Location spawn() {
        String worldName = getConfig().getString("spawn.world");
        World world = worldName == null ? null : getServer().getWorld(worldName);
        if (world == null) return null;
        Location location = new Location(world, getConfig().getDouble("spawn.x"), getConfig().getDouble("spawn.y"),
                getConfig().getDouble("spawn.z"), (float) getConfig().getDouble("spawn.yaw"),
                (float) getConfig().getDouble("spawn.pitch"));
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
        String[] entries = {"golden-carrot", "return-scroll", "protection-scroll"};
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
        var returnScroll = CustomStack.getInstance(RETURN);
        var protectionScroll = CustomStack.getInstance(PROTECTION);
        if ((chances[1] > 0 && returnScroll == null) || (chances[2] > 0 && protectionScroll == null)) {
            player.sendMessage("보급 상자의 보상 아이템을 불러오지 못했습니다.");
            return;
        }
        // Ensure every possible reward can fit before rolling. Failed openings cannot reroll for free.
        for (int index = 0; index < entries.length; index++) {
            if (chances[index] == 0) continue;
            ItemStack reward = reward(index, returnScroll, protectionScroll);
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
        ItemStack reward = reward(selected, returnScroll, protectionScroll);
        ItemStack[] updated = withReward(slots, held, reward, counts[selected], inventory.getMaxStackSize());
        if (updated == null) return;
        inventory.setStorageContents(updated);
        String[] names = {"황금 당근", "마을 귀환권", "인벤토리 보호권"};
        player.sendMessage("겨울 보급 상자에서 " + names[selected] + " " + counts[selected] + "개를 얻었습니다.");
    }

    private static ItemStack reward(int index, CustomStack returnScroll, CustomStack protectionScroll) {
        return switch (index) {
            case 0 -> new ItemStack(Material.GOLDEN_CARROT);
            case 1 -> returnScroll.getItemStack();
            case 2 -> protectionScroll.getItemStack();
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
