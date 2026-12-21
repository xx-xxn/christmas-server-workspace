package kr.xmas.winternpc;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import kr.xmas.wintereconomy.api.Economy;

public final class CosmeticShops implements Listener {
    private final WinterNPC plugin;
    public CosmeticShops(WinterNPC plugin){this.plugin=plugin;}
    public static boolean open(WinterNPC plugin, Player player, NpcStore.Npc npc){
        String kind=switch (String.valueOf(npc.shop())) {case "cosmetics-title" -> "title"; case "cosmetics-wardrobe" -> "wardrobe"; default -> null;};
        if(kind==null || !npc.actions().contains(NpcStore.Action.SHOP))return false;
        new CosmeticShops(plugin).show(player,kind);
        return true;
    }
    private void show(Player player,String kind){
        var menu=new VendorMenu(player.getUniqueId(),kind);
        menu.inventory=Bukkit.createInventory(menu,27,Component.text(kind.equals("title")?"칭호 뽑기 상점":"치장 상점"));
        ItemStack crate=crate(kind);
        if(crate!=null) {
            crate.lore(List.of(Component.text("구매 "+price(kind)+"원")));
            menu.inventory.setItem(11,crate);
        }
        var book=new ItemStack(Material.WRITABLE_BOOK);
        book.editMeta(m->m.displayName(Component.text(kind.equals("title")?"내 칭호 · 도감":"내 치장 · 도감")));
        menu.inventory.setItem(15,book);
        player.openInventory(menu.inventory);
    }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if(!(event.getView().getTopInventory().getHolder() instanceof VendorMenu menu))return;
        event.setCancelled(true);
        if(!(event.getWhoClicked() instanceof Player p)||!p.getUniqueId().equals(menu.owner)
                ||!event.isLeftClick()||event.isShiftClick())return;
        if(menu.kind.equals("casino"))return;
        int slot=event.getRawSlot();
        if(slot!=11&&slot!=15)return;
        Bukkit.getScheduler().runTask(plugin,()->{
            if(p.getOpenInventory().getTopInventory().getHolder()!=menu)return;
            if(slot==15)p.performCommand(menu.kind.equals("title")?"칭호":"치장");
            else buy(p,menu.kind);
        });
    }

    @EventHandler public void onDrag(InventoryDragEvent event) {
        if(event.getView().getTopInventory().getHolder() instanceof VendorMenu)event.setCancelled(true);
    }

    private long price(String kind) { return kind.equals("title")?3_000:5_000; }

    private void buy(Player p,String kind) {
        var item=crate(kind);
        var economy=Bukkit.getServicesManager().load(Economy.class);
        if(item==null||economy==null){p.sendMessage("상점 준비 중입니다.");return;}
        int slot=p.getInventory().firstEmpty();
        if(slot<0){p.sendMessage("인벤토리에 빈칸이 필요합니다.");return;}
        if(economy.withdraw(p.getUniqueId(),price(kind))!=Economy.Result.SUCCESS){
            p.sendMessage("잔액을 확인해 주세요.");return;
        }
        p.getInventory().setItem(slot,item);
        p.sendMessage("상자 1개를 구매했습니다.");
    }

    private ItemStack crate(String kind) {
        if(kind.equals("title")){
            var item=new ItemStack(Material.CHEST);
            item.editMeta(meta->{
                meta.displayName(Component.text("칭호 상자",NamedTextColor.AQUA));
                meta.getPersistentDataContainer().set(new NamespacedKey("winteridentity","cosmetic_item"),PersistentDataType.STRING,"title_crate");
            });
            return item;
        }
        try {
            var plugin=Bukkit.getPluginManager().getPlugin("WinterWardrobe");
            if(plugin==null)return null;
            var factory=plugin.getClass().getDeclaredMethod("crateStack");
            factory.setAccessible(true);
            return (ItemStack)factory.invoke(plugin);
        } catch(ReflectiveOperationException ex){this.plugin.getLogger().warning(ex.toString());return null;}
    }

    private static final class VendorMenu implements InventoryHolder {
        final UUID owner;
        final String kind;
        Inventory inventory;
        VendorMenu(UUID owner,String kind){this.owner=owner;this.kind=kind;}
        @Override public Inventory getInventory(){return inventory;}
    }
}



