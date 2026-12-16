package kr.xmas.winterfarming;

import dev.lone.itemsadder.api.CustomStack;
import dev.lone.itemsadder.api.ItemsAdder;
import dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent;
import io.papermc.paper.event.player.PlayerPickBlockEvent;
import io.papermc.paper.event.player.PlayerPickEntityEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import kr.xmas.winterfarming.FarmStore.Plant;
import kr.xmas.winterfarming.FarmStore.Position;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Farmland;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.*;
import java.util.logging.Level;

public final class WinterFarming extends JavaPlugin implements Listener {
    private static final String NAMESPACE = "winterfarming:";
    private static final String FARMLAND = "frost_farmland";
    private static final String HOE = "frost_hoe";
    private static final int BLUE_ICE_RADIUS = 3;
    private static final String CORNER = "frost_farmland_corner_visual";
    private static final double CORNER_OFFSET = 7.25 / 16;
    private static final List<BlockFace> CARDINAL = List.of(BlockFace.NORTH, BlockFace.SOUTH,
            BlockFace.WEST, BlockFace.EAST);
    private final Random random = new Random();
    private final Map<Position, View> views = new HashMap<>();
    private final Map<String, ItemStack> models = new HashMap<>();
    private FarmStore store;
    private NamespacedKey plotKey;
    private NamespacedKey qualityKey;
    private NamespacedKey recipeKey;
    private long maturityTicks;
    private boolean loaded;

    private static final class View {
        ItemDisplay bed;
        final Map<Integer, ItemDisplay> corners = new HashMap<>();
        ItemDisplay crop;
        Interaction target;
        int edgeMask = -1;

        void removeCrop() {
            if (crop != null) crop.remove();
            if (target != null) target.remove();
            crop = null;
            target = null;
        }

        void remove() {
            if (bed != null) bed.remove();
            corners.values().forEach(Entity::remove);
            removeCrop();
        }
    }

    @Override public void onEnable() {
        if (!getServer().getPluginManager().isPluginEnabled("ItemsAdder")) {
            getLogger().severe("ItemsAdder failed to start. WinterFarming requires an enabled ItemsAdder instance.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        saveDefaultConfig();
        maturityTicks = Math.max(3L, getConfig().getInt("fantasy-growth-seconds", 2100) * 20L);
        plotKey = new NamespacedKey(this, "plot");
        qualityKey = new NamespacedKey(this, "quality");
        recipeKey = new NamespacedKey(this, HOE);
        store = new FarmStore(getDataFolder().toPath().resolve("farm.yml"));
        try {
            store.load();
        } catch (Exception error) {
            getLogger().log(Level.SEVERE, "Could not read farm.yml", error);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        loaded = true;
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTask(this, this::reloadItems);
        getServer().getScheduler().runTaskTimer(this, this::grow, 20, 20);
        getServer().getScheduler().runTaskTimer(this, this::save, 1200, 1200);
    }

    @Override public void onDisable() {
        if (!loaded) return;
        save();
        views.values().forEach(View::remove);
        views.clear();
        getServer().removeRecipe(recipeKey);
    }

    @EventHandler public void onItemsLoaded(ItemsAdderLoadDataEvent event) {
        getServer().getScheduler().runTask(this, this::reloadItems);
    }

    private void reloadItems() {
        if (!ItemsAdder.areItemsLoaded()) return;
        models.clear();
        getServer().removeRecipe(recipeKey);
        List<String> ids = new ArrayList<>(List.of(FARMLAND, HOE, CORNER));
        for (int mask = 0; mask < 16; mask++) ids.add(bedModel(mask));
        for (Crop crop : Crop.values()) {
            ids.add(crop.id());
            ids.add(crop.id() + "_seeds");
            for (Crop.Grade grade : crop.grades()) ids.add(grade.itemId(crop));
            for (int stage = 0; stage <= 3; stage++) ids.add(stageId(crop, stage));
        }
        for (String id : ids) {
            CustomStack entry = CustomStack.getInstance(NAMESPACE + id);
            if (entry != null) models.put(id, entry.getItemStack().clone());
        }
        if (models.size() != ids.size()) {
            ids.removeAll(models.keySet());
            models.clear();
            views.values().forEach(View::remove);
            views.clear();
            getLogger().warning("ItemsAdder content incomplete: " + String.join(", ", ids));
            return;
        }
        var recipe = new ShapedRecipe(recipeKey, item(HOE));
        recipe.shape("II ", " S ", " S ");
        recipe.setIngredient('I', Material.BLUE_ICE);
        recipe.setIngredient('S', Material.STICK);
        getServer().addRecipe(recipe);
        store.beds.keySet().forEach(this::refresh);
    }

    private String stageId(Crop crop, int stage) {
        return crop.id() + "_stage_" + stage;
    }

    private ItemStack item(String id) {
        return models.get(id).clone();
    }

    private String customId(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !ItemsAdder.areItemsLoaded()) return "";
        CustomStack entry = CustomStack.byItemStack(stack);
        return entry == null ? "" : entry.getNamespacedID();
    }

    private boolean usable(Player player) {
        if (!models.isEmpty() && player.hasResourcePack()) return true;
        player.sendActionBar(Component.text("ItemsAdder 리소스팩을 적용한 뒤 다시 시도하세요."));
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void validatePlacement(BlockPlaceEvent event) {
        Position position = Position.of(event.getBlock());
        Position below = Position.of(event.getBlock().getRelative(BlockFace.DOWN));
        if (!event.canBuild()) return;
        if ((store.beds.containsKey(position) || store.beds.get(below) != null)
                || (customId(event.getItemInHand()).equals(NAMESPACE + FARMLAND) && !usable(event.getPlayer()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void placeBed(BlockPlaceEvent event) {
        if (!event.canBuild() || !customId(event.getItemInHand()).equals(NAMESPACE + FARMLAND)) return;
        Block block = event.getBlock();
        var farmland = (Farmland) Material.FARMLAND.createBlockData();
        farmland.setMoisture(farmland.getMaximumMoisture());
        block.setBlockData(farmland, false);
        Position position = Position.of(block);
        store.beds.put(position, null);
        refreshEdges(position);
        for (BlockFace face : CARDINAL) {
            if (!store.beds.containsKey(neighbor(position, face))) continue;
            Location seam = block.getLocation().add(.5 + face.getModX() * .5, .96,
                    .5 + face.getModZ() * .5);
            block.getWorld().spawnParticle(Particle.BLOCK, seam, 5, face.getModZ() == 0 ? .03 : .22,
                    .035, face.getModX() == 0 ? .03 : .22, .02, Material.DIRT.createBlockData());
        }
        save();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void plant(PlayerInteractEvent event) {
        Block bed = event.getClickedBlock();
        if (bed == null || !store.beds.containsKey(Position.of(bed))) return;
        if (event.getAction() == Action.PHYSICAL) {
            event.setCancelled(true);
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND
                || event.useInteractedBlock() == Event.Result.DENY
                || event.useItemInHand() == Event.Result.DENY || !mayEdit(event.getPlayer())) return;
        String id = customId(event.getItem());
        for (Crop crop : Crop.values()) {
            if (!id.equals(NAMESPACE + crop.id() + "_seeds")) continue;
            event.setCancelled(true);
            Position position = Position.of(bed);
            Player player = event.getPlayer();
            if (store.beds.get(position) != null) {
                player.sendActionBar(Component.text("이미 작물이 심어져 있습니다."));
                return;
            }
            if (bed.getType() != Material.FARMLAND || !usable(player)) return;
            if (!clearAbove(bed)) {
                player.sendActionBar(Component.text("경작지 위 공간을 비워 주세요."));
                return;
            }
            store.beds.put(position, new Plant(crop, 0, 0));
            if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
                event.getItem().setAmount(event.getItem().getAmount() - 1);
            }
            refreshCrop(position);
            Location soil = bed.getLocation().add(.5, .96, .5);
            player.swingMainHand();
            bed.getWorld().playSound(soil, Sound.ITEM_CROP_PLANT, SoundCategory.BLOCKS, .8f, 1f);
            save();
            return;
        }
    }

    private boolean clearAbove(Block bed) {
        Block above = bed.getRelative(BlockFace.UP);
        return above.isEmpty() || above.getType() == Material.SNOW;
    }

    private void grow() {
        if (models.isEmpty()) return;
        for (var entry : store.beds.entrySet()) {
            Plant plant = entry.getValue();
            if (plant == null || plant.stage() == 3) continue;
            Block bed = entry.getKey().loadedBlock();
            if (bed == null || bed.getType() != Material.FARMLAND || !clearAbove(bed)
                    || (plant.crop().fantasy() && !active(bed))) continue;
            int stage = plant.stage();
            long ticks = plant.ticks();
            if (plant.crop().fantasy()) {
                ticks = Math.min(maturityTicks, ticks + 20);
                stage = (int) (ticks * 3 / maturityTicks);
            } else if (randomGrowth(bed)) {
                stage++;
            }
            entry.setValue(new Plant(plant.crop(), stage, ticks));
            if (stage != plant.stage()) refreshCrop(entry.getKey());
        }
    }

    private static boolean active(Block bed) {
        for (int dx = -BLUE_ICE_RADIUS; dx <= BLUE_ICE_RADIUS; dx++) {
            for (int dz = -BLUE_ICE_RADIUS; dz <= BLUE_ICE_RADIUS; dz++) {
                if (dx == 0 && dz == 0) continue;
                int x = bed.getX() + dx;
                int z = bed.getZ() + dz;
                World world = bed.getWorld();
                if (world.isChunkLoaded(x >> 4, z >> 4)
                        && world.getBlockAt(x, bed.getY(), z).getType() == Material.BLUE_ICE) return true;
            }
        }
        return false;
    }

    private boolean randomGrowth(Block bed) {
        Block air = bed.getRelative(BlockFace.UP);
        World world = bed.getWorld();
        Integer speed = world.getGameRuleValue(GameRules.RANDOM_TICK_SPEED);
        if (speed == null || speed <= 0 || air.getLightLevel() < 9) return false;
        double fertility = 1;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = bed.getX() + dx;
                int z = bed.getZ() + dz;
                if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                if (world.getBlockAt(x, bed.getY(), z).getBlockData() instanceof Farmland soil) {
                    int value = soil.getMoisture() == 0 ? 1 : 3;
                    fertility += dx == 0 && dz == 0 ? value : value / 4.0;
                }
            }
        }
        Position spot = Position.of(bed);
        Crop crop = store.beds.get(spot).crop();
        boolean eastWest = sameCrop(spot, crop, -1, 0) || sameCrop(spot, crop, 1, 0);
        boolean northSouth = sameCrop(spot, crop, 0, -1) || sameCrop(spot, crop, 0, 1);
        boolean diagonal = sameCrop(spot, crop, -1, -1) || sameCrop(spot, crop, -1, 1)
                || sameCrop(spot, crop, 1, -1) || sameCrop(spot, crop, 1, 1);
        if ((eastWest && northSouth) || diagonal) fertility /= 2;
        int bound = (int) (25 / fertility) + 1;
        return random.nextDouble() < -Math.expm1(20.0 * speed * Math.log1p(-1.0 / (4096 * bound)));
    }

    private boolean sameCrop(Position origin, Crop crop, int dx, int dz) {
        Plant adjacent = store.beds.get(new Position(origin.worldId(), origin.x() + dx, origin.y(), origin.z() + dz));
        return adjacent != null && adjacent.crop() == crop;
    }

    private Position neighbor(Position position, BlockFace face) {
        return new Position(position.worldId(), position.x() + face.getModX(),
                position.y(), position.z() + face.getModZ());
    }

    private String bedModel(int mask) {
        return FARMLAND + "_visual_" + mask;
    }

    private void refreshEdges(Position position) {
        // A placed or removed diagonal can change a concave corner on an adjacent plot.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                refreshBed(new Position(position.worldId(), position.x() + dx, position.y(),
                        position.z() + dz), false);
            }
        }
    }

    private void refresh(Position position) {
        refreshBed(position, true);
        refreshCrop(position);
    }

    private void refreshBed(Position position, boolean reload) {
        Block bed = position.loadedBlock();
        if (bed == null || bed.getType() != Material.FARMLAND || models.isEmpty()
                || !store.beds.containsKey(position)) {
            View removed = views.remove(position);
            if (removed != null) removed.remove();
            return;
        }
        View view = views.computeIfAbsent(position, key -> new View());
        int mask = 0;
        // The fixed item renderer places each horizontal model face on the opposite world side.
        for (int index = 0; index < CARDINAL.size(); index++) {
            BlockFace worldSide = CARDINAL.get(index).getOppositeFace();
            if (!store.beds.containsKey(neighbor(position, worldSide))) mask |= 1 << index;
        }
        Location center = bed.getLocation().add(.5, .5, .5);
        if (view.bed == null || !view.bed.isValid()) {
            view.bed = display(center, bedModel(mask));
        } else if (view.edgeMask != mask || reload) {
            view.bed.setItemStack(item(bedModel(mask)));
        }
        view.edgeMask = mask;

        for (int z = 0; z < 2; z++) {
            for (int x = 0; x < 2; x++) {
                BlockFace ns = CARDINAL.get(z);
                BlockFace we = CARDINAL.get(2 + x);
                Position nearZ = neighbor(position, ns);
                boolean innerCorner = store.beds.containsKey(nearZ)
                        && store.beds.containsKey(neighbor(position, we))
                        && !store.beds.containsKey(neighbor(nearZ, we));
                int corner = z * 2 + x;
                ItemDisplay existing = view.corners.get(corner);
                if (!innerCorner) {
                    if (existing != null) {
                        existing.remove();
                        view.corners.remove(corner);
                    }
                } else if (existing == null || !existing.isValid()) {
                    Location at = center.clone().add(we.getModX() * CORNER_OFFSET, 0, ns.getModZ() * CORNER_OFFSET);
                    view.corners.put(corner, display(at, CORNER));
                } else if (reload) {
                    existing.setItemStack(item(CORNER));
                }
            }
        }
    }

    private void refreshCrop(Position position) {
        View view = views.get(position);
        Block bed = position.loadedBlock();
        if (view == null || bed == null || models.isEmpty()) return;
        Plant plant = store.beds.get(position);
        if (plant == null || !clearAbove(bed)) {
            view.removeCrop();
            return;
        }
        Location soil = bed.getLocation().add(.5, .9375, .5);
        String model = stageId(plant.crop(), plant.stage());
        if (view.crop == null || !view.crop.isValid()) {
            view.crop = display(soil.clone().add(0, .5, 0), model);
        } else {
            view.crop.setItemStack(item(model));
        }
        if (view.target == null || !view.target.isValid()) {
            view.target = bed.getWorld().spawn(soil, Interaction.class, entity -> {
                entity.setPersistent(false);
                entity.setInteractionWidth(.85f);
                entity.setInteractionHeight(plant.crop().height(plant.stage()));
                entity.setResponsive(true);
                entity.getPersistentDataContainer().set(plotKey, PersistentDataType.STRING, position.toString());
            });
        } else {
            view.target.setInteractionHeight(plant.crop().height(plant.stage()));
        }
    }

    private ItemDisplay display(Location location, String model) {
        return location.getWorld().spawn(location, ItemDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setInvulnerable(true);
            entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            entity.setItemStack(item(model));
        });
    }

    private Position position(Entity entity) {
        String encoded = entity.getPersistentDataContainer().get(plotKey, PersistentDataType.STRING);
        return encoded == null ? null : Position.parse(encoded);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void attackCrop(PrePlayerAttackEntityEvent event) {
        Position position = position(event.getAttacked());
        if (position == null || (event.willAttack() && event.isCancelled())) return;
        event.setCancelled(true);
        Plant plant = store.beds.get(position);
        Player player = event.getPlayer();
        if (plant == null || !mayEdit(player)) return;
        if (player.getGameMode() == GameMode.CREATIVE) {
            if (!player.hasPermission("winterfarming.admin")) return;
            harvest(position, plant, 0);
        } else if (usable(player)) {
            harvest(position, plant, plant.crop().harvestCount(plant.stage(), random));
        }
    }

    private boolean mayEdit(Player player) {
        GameMode mode = player.getGameMode();
        return mode == GameMode.SURVIVAL || mode == GameMode.CREATIVE;
    }

    private void harvest(Position position, Plant plant, int count) {
        Block bed = position.loadedBlock();
        if (bed == null) return;
        store.beds.put(position, null);
        refreshCrop(position);
        save();
        Location dropAt = bed.getLocation().add(.5, 1.05, .5);
        for (int index = 0; index < count; index++) {
            Crop crop = plant.crop();
            Crop.Grade grade = crop.quality(random);
            ItemStack item = item(grade.itemId(crop));
            item.editMeta(meta -> {
                meta.displayName(Component.text("★ ", TextColor.color(grade.color()))
                        .append(Component.text(grade.label() + " " + crop.label(), NamedTextColor.WHITE))
                        .decoration(TextDecoration.ITALIC, false));
                meta.getPersistentDataContainer().set(qualityKey, PersistentDataType.STRING, grade.label());
            });
            bed.getWorld().dropItemNaturally(dropAt, item);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void guardBed(BlockBreakEvent event) {
        Position position = Position.of(event.getBlock());
        if (!store.beds.containsKey(position)) return;
        if (store.beds.get(position) != null || models.isEmpty()) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text("작물을 먼저 제거하거나 ItemsAdder 설정을 확인하세요."));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void breakBed(BlockBreakEvent event) {
        Position position = Position.of(event.getBlock());
        if (!store.beds.containsKey(position)) return;
        store.beds.remove(position);
        refreshEdges(position);
        event.setDropItems(false);
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation().add(.5, .5, .5), item(FARMLAND));
        }
        save();
    }

    @EventHandler(ignoreCancelled = true) public void fade(BlockFadeEvent event) {
        if (customBed(event.getBlock())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true) public void snow(BlockFormEvent event) {
        if (event.getNewState().getType() == Material.SNOW
                && store.beds.get(Position.of(event.getBlock().getRelative(BlockFace.DOWN))) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true) public void moisture(MoistureChangeEvent event) {
        if (customBed(event.getBlock())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true) public void entityChange(EntityChangeBlockEvent event) {
        Block block = event.getBlock();
        if (customBed(block) || store.beds.get(Position.of(block.getRelative(BlockFace.DOWN))) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true) public void extend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> pistonHits(block, event.getDirection()))) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true) public void retract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> pistonHits(block, event.getDirection().getOppositeFace()))) {
            event.setCancelled(true);
        }
    }

    private boolean pistonHits(Block block, BlockFace direction) {
        Block destination = block.getRelative(direction);
        return customBed(block) || customBed(destination)
                || store.beds.get(Position.of(destination.getRelative(BlockFace.DOWN))) != null;
    }

    @EventHandler(ignoreCancelled = true) public void fluid(BlockFromToEvent event) {
        if (store.beds.get(Position.of(event.getToBlock().getRelative(BlockFace.DOWN))) != null) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true) public void blockExplosion(BlockExplodeEvent event) {
        event.blockList().removeIf(this::customBed);
    }

    @EventHandler(ignoreCancelled = true) public void entityExplosion(EntityExplodeEvent event) {
        event.blockList().removeIf(this::customBed);
    }

    private boolean customBed(Block block) {
        return store.beds.containsKey(Position.of(block));
    }

    @EventHandler public void loadChunk(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        getServer().getScheduler().runTask(this, () -> {
            if (chunk.isLoaded()) store.beds.keySet().stream().filter(position -> inChunk(position, chunk)).forEach(this::refresh);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void unloadChunk(ChunkUnloadEvent event) {
        var entries = views.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            if (!inChunk(entry.getKey(), event.getChunk())) continue;
            entry.getValue().remove();
            entries.remove();
        }
    }

    private boolean inChunk(Position position, Chunk chunk) {
        return position.worldId().equals(chunk.getWorld().getUID())
                && position.x() >> 4 == chunk.getX() && position.z() >> 4 == chunk.getZ();
    }

    @EventHandler(ignoreCancelled = true) public void pickEntity(PlayerPickEntityEvent event) {
        Position position = position(event.getEntity());
        Plant plant = store.beds.get(position);
        if (plant == null || event.getPlayer().getGameMode() != GameMode.CREATIVE || models.isEmpty()) return;
        event.setCancelled(true);
        pick(event.getPlayer(), event.getTargetSlot(), plant.crop().id() + "_seeds");
    }

    @EventHandler(ignoreCancelled = true) public void pickBed(PlayerPickBlockEvent event) {
        if (!customBed(event.getBlock()) || event.getPlayer().getGameMode() != GameMode.CREATIVE || models.isEmpty()) return;
        event.setCancelled(true);
        pick(event.getPlayer(), event.getTargetSlot(), FARMLAND);
    }

    private void pick(Player player, int slot, String id) {
        if (slot < 0 || slot > 8) slot = player.getInventory().getHeldItemSlot();
        ItemStack previous = player.getInventory().getItem(slot);
        if (previous != null && !previous.isEmpty() && !customId(previous).equals(NAMESPACE + id)) {
            int empty = player.getInventory().firstEmpty();
            if (empty < 0) return;
            player.getInventory().setItem(empty, previous);
        }
        if (!customId(previous).equals(NAMESPACE + id)) player.getInventory().setItem(slot, item(id));
        player.getInventory().setHeldItemSlot(slot);
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equals("remove") && sender instanceof Player player) {
            var result = player.getWorld().rayTrace(player.getEyeLocation(), player.getEyeLocation().getDirection(),
                    5, FluidCollisionMode.NEVER, true, 0,
                    entity -> entity instanceof Interaction && position(entity) != null);
            Position position = result == null || result.getHitEntity() == null ? null : position(result.getHitEntity());
            Plant plant = store.beds.get(position);
            if (plant != null) harvest(position, plant, 0);
            else sender.sendMessage("5블록 이내의 작물을 바라보고 실행하세요.");
            return true;
        }
        if (args.length == 1 && args[0].equals("status") && sender instanceof Player player) {
            var result = player.getWorld().rayTrace(player.getEyeLocation(), player.getEyeLocation().getDirection(),
                    5, FluidCollisionMode.NEVER, true, 0,
                    entity -> entity instanceof Interaction && position(entity) != null);
            Position position = result == null ? null : result.getHitEntity() != null
                    ? position(result.getHitEntity()) : result.getHitBlock() != null ? Position.of(result.getHitBlock()) : null;
            Plant plant = store.beds.get(position);
            if (plant == null) {
                sender.sendMessage("5블록 이내의 심어진 작물이나 그 경작지를 바라보세요.");
                return true;
            }
            Block bed = position.loadedBlock();
            if (bed == null) return true;
            sender.sendMessage(plant.crop().label() + " " + plant.stage() + "/3단계");
            if (models.isEmpty()) sender.sendMessage("ItemsAdder 작물 모델을 불러오지 못했습니다.");
            if (bed.getType() != Material.FARMLAND) sender.sendMessage("경작지 블록이 변경되었습니다.");
            if (!clearAbove(bed)) sender.sendMessage("경작지 위 공간이 막혀 있습니다.");
            if (plant.crop().fantasy()) {
                sender.sendMessage("성장 시간 " + plant.ticks() / 20 + "초 / " + maturityTicks / 20 + "초");
                if (!active(bed)) sender.sendMessage("같은 높이에서 가로·세로 각각 3칸 이내에 푸른 얼음이 필요합니다.");
            } else {
                int light = bed.getRelative(BlockFace.UP).getLightLevel();
                Integer speed = bed.getWorld().getGameRuleValue(GameRules.RANDOM_TICK_SPEED);
                sender.sendMessage("밝기 " + light + "/15 (최소 9), randomTickSpeed " + speed + " (최소 1)");
            }
            return true;
        }
        if (args.length < 3 || args.length > 4 || !args[0].equals("give")) return false;
        Player target = Bukkit.getPlayerExact(args[1]);
        String id = args[2];
        if (target == null || !models.containsKey(id) || id.matches(".*_(stage_[0-3]|visual_[0-9]+|corner_visual)$")) {
            sender.sendMessage("대상 플레이어와 아이템 ID를 확인하세요.");
            return true;
        }
        int amount;
        try {
            amount = args.length == 4 ? Integer.parseInt(args[3]) : 1;
        } catch (NumberFormatException error) {
            return false;
        }
        if (amount < 1 || amount > 64) return false;
        ItemStack stack = item(id);
        stack.setAmount(amount);
        target.getInventory().addItem(stack).values().forEach(left -> target.getWorld().dropItemNaturally(target.getLocation(), left));
        sender.sendMessage(target.getName() + "에게 " + id + " " + amount + "개를 지급했습니다.");
        return true;
    }

    private void save() {
        try {
            store.save();
        } catch (IOException error) {
            getLogger().log(Level.SEVERE, "Could not save WinterFarming state", error);
        }
    }
}
