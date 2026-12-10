package kr.xmas.winterfishing;

import dev.lone.itemsadder.api.CustomStack;
import dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent;
import dev.lone.itemsadder.api.ItemsAdder;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.*;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public final class WinterFishing extends JavaPlugin implements Listener {
    private static final String NAMESPACE = "winterfishing:";
    private static final String ROD_ID = "frost_rod";
    enum Tier { VANILLA, SHELL, COMMON, RARE, LEGENDARY, MYTHIC }
    record Species(String id, String korean, Material material, Tier tier) {}
    private static final Species[] FISH = {
        new Species("pollock", "명태", Material.COD, Tier.VANILLA),
        new Species("arctic_char", "북극곤들매기", Material.SALMON, Tier.VANILLA),
        new Species("puffer", "자주복", Material.PUFFERFISH, Tier.VANILLA),
        new Species("atlantic_halibut", "대서양 넙치", Material.COD, Tier.RARE),
        new Species("herring", "청어", Material.COD, Tier.COMMON),
        new Species("capelin", "열빙어", Material.COD, Tier.COMMON),
        new Species("mackerel", "고등어", Material.COD, Tier.COMMON),
        new Species("sablefish", "은대구", Material.COD, Tier.RARE),
        new Species("wolffish", "늑대고기", Material.COD, Tier.RARE),
        new Species("red_rockfish", "볼락", Material.COD, Tier.RARE),
        new Species("halfbeak", "학치", Material.COD, Tier.RARE),
        new Species("scallop", "가리비", Material.COD, Tier.SHELL),
        new Species("mussel", "홍합", Material.COD, Tier.SHELL),
        new Species("clam", "바지락", Material.COD, Tier.SHELL),
        new Species("greenland_shark", "그린란드상어", Material.COD, Tier.LEGENDARY),
        new Species("deep_sea_angler", "심해아귀", Material.COD, Tier.LEGENDARY),
        new Species("glacier_dragonfish", "빙하룡어", Material.COD, Tier.MYTHIC)
    };
    private NamespacedKey fishKey;
    private NamespacedKey rodKey;
    private NamespacedKey castKey;
    private NamespacedKey recipeKey;
    private final Random random = new Random();
    private final Map<String, Species> byId = new LinkedHashMap<>();
    private final Map<String, ItemStack> templates = new HashMap<>();

    @Override
    public void onEnable() {
        if (!getServer().getPluginManager().isPluginEnabled("ItemsAdder")) {
            getLogger().severe("ItemsAdder did not enable. WinterFishing requires ItemsAdder.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        saveDefaultConfig();
        fishKey = new NamespacedKey(this, "species");
        rodKey = new NamespacedKey(this, ROD_ID);
        castKey = new NamespacedKey(this, "frost_cast");
        recipeKey = new NamespacedKey(this, "frost_rod_recipe");
        for (Species species : FISH) {
            byId.put(species.id(), species);
        }
        Objects.requireNonNull(getCommand("winterfish")).setTabCompleter(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTask(this, this::loadItems);
    }

    @Override
    public void onDisable() {
        if (recipeKey != null) getServer().removeRecipe(recipeKey);
    }

    @EventHandler
    public void onItemsAdderLoad(ItemsAdderLoadDataEvent event) {
        getServer().getScheduler().runTask(this, this::loadItems);
    }

    private void loadItems() {
        templates.clear();
        getServer().removeRecipe(recipeKey);
        if (!ItemsAdder.areItemsLoaded()) return;

        List<String> ids = new ArrayList<>();
        ids.add(ROD_ID);
        for (Species species : FISH) {
            ids.add(species.id());
        }

        var missing = new ArrayList<String>();
        for (String id : ids) {
            CustomStack template = CustomStack.getInstance(NAMESPACE + id);
            if (template == null) {
                missing.add(id);
            } else {
                templates.put(id, template.getItemStack().clone());
            }
        }
        if (!missing.isEmpty()) {
            templates.clear();
            getLogger().warning("Missing ItemsAdder items: " + String.join(", ", missing));
            return;
        }

        ShapedRecipe recipe = new ShapedRecipe(recipeKey, makeRod());
        recipe.shape(" RI", "RS#", "N #");
        recipe.setIngredient('R', Material.BLUE_ICE);
        recipe.setIngredient('I', Material.STICK);
        recipe.setIngredient('S', Material.STICK);
        recipe.setIngredient('#', Material.STRING);
        recipe.setIngredient('N', Material.STICK);
        getServer().addRecipe(recipe);
        getLogger().info("WinterFishing ready in all worlds (" + ids.size() + " ItemsAdder item IDs).");
    }

    private ItemStack makeRod() {
        ItemStack item = templates.get(ROD_ID).clone();
        item.editMeta(meta -> meta.getPersistentDataContainer().set(rodKey, PersistentDataType.BYTE, (byte) 1));
        return item;
    }

    private ItemStack makeFish(Species species) {
        ItemStack item = templates.get(species.id()).clone();
        item.editMeta(meta -> meta.getPersistentDataContainer().set(fishKey, PersistentDataType.STRING, species.id()));
        return item;
    }

    private String tierName(Tier t) {
        return switch(t) { case SHELL -> "조개류"; case COMMON -> "보통"; case RARE -> "희귀"; case LEGENDARY -> "전설"; case MYTHIC -> "신화"; default -> "기본"; };
    }
    private boolean isFrostRod(ItemStack item) {
        if (item.getType() != Material.FISHING_ROD) return false;
        if (item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(rodKey, PersistentDataType.BYTE)) {
            return true;
        }
        CustomStack custom = CustomStack.byItemStack(item);
        return custom != null && (NAMESPACE + ROD_ID).equals(custom.getNamespacedID());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordCast(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.FISHING || event.getHand() == null || templates.isEmpty()) return;
        ItemStack rod = event.getPlayer().getInventory().getItem(event.getHand());
        event.getHook().getPersistentDataContainer().set(castKey, PersistentDataType.BYTE, (byte) (isFrostRod(rod) ? 1 : 0));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCatch(PlayerFishEvent event) {
        if (templates.isEmpty() || event.getState() != PlayerFishEvent.State.CAUGHT_FISH
                || !(event.getCaught() instanceof Item caught)) return;
        Material original = caught.getItemStack().getType();
        String standard = switch (original) {
            case COD -> "pollock";
            case SALMON -> "arctic_char";
            case PUFFERFISH -> "puffer";
            default -> null;
        };
        if (standard == null) return;
        Byte cast = event.getHook().getPersistentDataContainer().get(castKey, PersistentDataType.BYTE);
        if (cast == null) return;
        boolean frost = cast == 1;
        double chance = getConfig().getDouble(frost ? "frost-rod-winter-chance" : "normal-rod-winter-chance",
                frost ? 1 : .24);
        Species selected = random.nextDouble() < Math.max(0, Math.min(1, chance)) ? roll() : byId.get(standard);
        ItemStack drop = makeFish(selected);
        drop.setAmount(caught.getItemStack().getAmount());
        caught.setItemStack(drop);
        if (selected.tier() == Tier.LEGENDARY || selected.tier() == Tier.MYTHIC) {
            event.getPlayer().sendMessage("§b[겨울 낚시] §f" + selected.korean() + "§e 획득! §7(" + tierName(selected.tier()) + ")");
        }
    }

    private Species roll() {
        double r = random.nextDouble() * 100.0;
        Tier t = r < 45 ? Tier.SHELL : r < 77.9 ? Tier.COMMON : r < 96.9 ? Tier.RARE : r < 99.9 ? Tier.LEGENDARY : Tier.MYTHIC;
        List<Species> options = new ArrayList<>();
        for (Species s : FISH) if (s.tier() == t || (t == Tier.COMMON && (s.id().equals("pollock") || s.id().equals("arctic_char") || s.id().equals("puffer")))) options.add(s);
        return options.get(random.nextInt(options.size()));
    }
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean admin = sender.hasPermission("winterfish.admin");
        List<String> candidates = new ArrayList<>();
        if (args.length == 1) {
            candidates.add("list");
            if (admin) {
                candidates.add("give");
                candidates.add("reload");
            }
        } else if (admin && args.length > 1 && "give".equalsIgnoreCase(args[0])) {
            if (args.length == 2) {
                candidates.addAll(byId.keySet());
                candidates.add(ROD_ID);
            } else if (args.length == 3) {
                for (Player online : getServer().getOnlinePlayers()) {
                    if (!(sender instanceof Player viewer) || viewer.canSee(online)) {
                        candidates.add(online.getName());
                    }
                }
            }
        }
        if (candidates.isEmpty()) return List.of();
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return candidates.stream()
                .filter(candidate -> candidate.toLowerCase(Locale.ROOT).startsWith(prefix))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            sender.sendMessage("§b[WinterFishing] §f/winterfish give <id> [player] [amount]");
            sender.sendMessage("§7IDs: " + String.join(", ", byId.keySet()) + ", frost_rod");
            return true;
        }
        if (!sender.hasPermission("winterfish.admin")) { sender.sendMessage("§c권한이 없습니다."); return true; }
        if (args[0].equalsIgnoreCase("reload")) { reloadConfig(); sender.sendMessage("§a설정 다시 불러옴"); return true; }
        if (!args[0].equalsIgnoreCase("give") || args.length < 2) return false;
        Player target;
        if (args.length >= 3) target = getServer().getPlayerExact(args[2]);
        else target = sender instanceof Player p ? p : null;
        if (target == null) { sender.sendMessage("§c접속 중인 플레이어를 지정해 주세요."); return true; }
        int amount = 1;
        if (args.length >= 4) try { amount = Integer.parseInt(args[3]); } catch(NumberFormatException ex) { sender.sendMessage("§c수량은 숫자로 입력하세요."); return true; }
        if (amount < 1 || amount > 64) { sender.sendMessage("§c수량은 1~64 사이로 입력하세요."); return true; }
        if (templates.isEmpty()) {
            sender.sendMessage("§cItemsAdder 아이템이 아직 준비되지 않았습니다.");
            return true;
        }
        ItemStack item;
        if (args[1].equalsIgnoreCase(ROD_ID)) item = makeRod();
        else {
            Species s = byId.get(args[1].toLowerCase(Locale.ROOT));
            if (s == null) { sender.sendMessage("§c알 수 없는 ID입니다. /winterfish list"); return true; }
            item = makeFish(s);
        }
        item.setAmount(amount);
        Map<Integer,ItemStack> excess = target.getInventory().addItem(item);
        for (ItemStack overflow : excess.values()) target.getWorld().dropItemNaturally(target.getLocation(), overflow);
        sender.sendMessage("§a" + target.getName() + "에게 " + args[1] + " x" + amount + " 지급 완료");
        return true;
    }
}
