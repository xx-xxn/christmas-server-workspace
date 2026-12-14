package kr.xmas.villagerguard;

import io.papermc.paper.event.player.PlayerTradeEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

/** Ordinary villagers only. WinterNPC uses mannequins and its own shop UI. */
public final class WinterVillagerGuard extends JavaPlugin implements Listener {
    @Override public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("일반 주민 거래·번식 차단을 활성화했습니다.");
    }

    private void blockInteraction(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Villager)) return;
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) {
            event.getPlayer().sendActionBar(Component.text("주민 거래가 제한되어 있습니다. 마을 NPC 상점을 이용해 주세요."));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void interact(PlayerInteractEntityEvent event) {
        blockInteraction(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void interactAt(PlayerInteractAtEntityEvent event) {
        blockInteraction(event);
    }

    // Also guard a villager trade window already opened when the plugin loads,
    // and windows opened by another plugin. This event precedes the transaction.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void trade(PlayerTradeEvent event) {
        if (event.getVillager() instanceof Villager) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void breed(EntityBreedEvent event) {
        if (event.getEntity() instanceof Villager) event.setCancelled(true);
    }
}
