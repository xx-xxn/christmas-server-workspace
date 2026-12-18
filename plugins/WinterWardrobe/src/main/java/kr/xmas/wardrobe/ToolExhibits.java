package kr.xmas.wardrobe;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class ToolExhibits implements Listener {
    private static final int UPDATE_TICKS = 5;
    private static final float ANGLE_STEP = (float) (Math.PI / 12);
    private static final float SCALE = 1.08f;
    private static final double HEIGHT = 1.56;
    private static final String PERMISSION = "winterwardrobe.admin";

    private record Pedestal(UUID world, int x, int y, int z) {
        static Pedestal of(Location position) {
            return new Pedestal(position.getWorld().getUID(), position.getBlockX(),
                (int) Math.floor(position.getY() - HEIGHT + .001), position.getBlockZ());
        }
    }

    private final NamespacedKey marker;
    private final Map<Pedestal, ItemDisplay> exhibits = new HashMap<>();
    private float angle;

    ToolExhibits(WinterWardrobe plugin) {
        marker = new NamespacedKey(plugin, "tool_exhibit");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        for (var world : plugin.getServer().getWorlds()) {
            for (var entity : world.getEntitiesByClass(ItemDisplay.class)) track(entity);
        }
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::rotate, UPDATE_TICKS, UPDATE_TICKS);
    }

    static boolean canManage(Player player) {
        return player.hasPermission(PERMISSION);
    }

    void set(Player player, ItemStack model) {
        Block block = player.getTargetBlockExact(6, FluidCollisionMode.NEVER);
        if (block == null) {
            player.sendMessage("6블록 안에서 전시 받침 블록을 바라봐 주세요.");
            return;
        }

        Location center = block.getLocation().add(.5, HEIGHT, .5);
        Pedestal pedestal = Pedestal.of(center);
        ItemDisplay previous = exhibits.get(pedestal);
        if (model == null) {
            if (previous == null || !previous.isValid()) {
                player.sendMessage("이 블록에는 전시가 없습니다.");
                return;
            }
            previous.remove();
            exhibits.remove(pedestal);
            player.sendMessage("장비 전시를 제거했습니다.");
            return;
        }

        if (!block.getType().isSolid() || !block.getRelative(0, 1, 0).isEmpty()
                || center.getY() >= block.getWorld().getMaxHeight()) {
            player.sendMessage("위가 비어 있는 단단한 블록을 선택해 주세요.");
            return;
        }
        if (!block.getChunk().isEntitiesLoaded()) {
            player.sendMessage("전시 위치가 로드되는 중입니다. 잠시 뒤 다시 시도해 주세요.");
            return;
        }

        if (previous != null && previous.isValid()) {
            previous.setItemStack(model);
        } else {
            ItemDisplay display = block.getWorld().spawn(center, ItemDisplay.class, entity -> {
                entity.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
                entity.setPersistent(true);
                entity.setBillboard(Display.Billboard.FIXED);
                entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                entity.setDisplayWidth(1.5f);
                entity.setDisplayHeight(1.5f);
                entity.setViewRange(.65f);
                entity.setItemStack(model);
                entity.setTransformation(pose());
            });
            exhibits.put(pedestal, display);
        }
        player.sendMessage("블록 위에 공개 장비 전시를 설치했습니다.");
    }

    @EventHandler public void load(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) track(entity);
    }

    @EventHandler public void unload(EntitiesUnloadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (isExhibit(entity)) exhibits.remove(Pedestal.of(entity.getLocation()), entity);
        }
    }

    private boolean isExhibit(Entity entity) {
        return entity instanceof ItemDisplay
            && entity.getPersistentDataContainer().has(marker, PersistentDataType.BYTE);
    }

    private void track(Entity entity) {
        if (isExhibit(entity)) exhibits.put(Pedestal.of(entity.getLocation()), (ItemDisplay) entity);
    }

    private Transformation pose() {
        return new Transformation(new Vector3f(),
            new Quaternionf().rotationY(angle).rotateZ(-.28f), new Vector3f(SCALE), new Quaternionf());
    }

    private void rotate() {
        angle = (angle + ANGLE_STEP) % (float) (2 * Math.PI);
        exhibits.values().removeIf(display -> !display.isValid());
        if (exhibits.isEmpty()) return;
        Transformation frame = pose();
        for (ItemDisplay display : exhibits.values()) {
            display.setTransformation(frame);
            display.setInterpolationDuration(UPDATE_TICKS);
            display.setInterpolationDelay(0);
        }
    }

}
