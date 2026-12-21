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

public class ChristmasVillage extends JavaPlugin implements Listener {
    private static final String WORLD = "winter_spawn_new";
    private static final int GROUND = 64;
    private NamespacedKey vendor;

    @Override public void onEnable() {
        vendor = new NamespacedKey(this, "vendor");
        getServer().getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTask(this, () -> {
            var world = Bukkit.getWorld(WORLD);
            if (world == null) return;
            world.setSpawnLocation(new Location(world, .5, 67, .5, 0, 0));
            world.setGameRule(GameRules.SPAWN_MOBS, false);
            world.setGameRule(GameRules.ADVANCE_WEATHER, false);
            world.setStorm(false);
            world.getWorldBorder().setCenter(0,0);
            world.getWorldBorder().setSize(8192);
            int machines=0, vendors=0, displays=0;
            for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) {
                for(var entity:world.getChunkAt(x,z).getEntities()){
                    if(entity instanceof Interaction && entity.getPersistentDataContainer().getKeys().stream()
                        .anyMatch(k->k.getNamespace().equals("winterroulette"))) machines++;
                    var kind=entity.getPersistentDataContainer().get(vendor,PersistentDataType.STRING);
                    if ("title".equals(kind)||"wardrobe".equals(kind)) {entity.remove();continue;}
                    if ("casino".equals(kind))vendors++;
                    if(entity instanceof ItemDisplay && entity.getPersistentDataContainer().getKeys().stream()
                        .anyMatch(k->k.getNamespace().equals("winterwardrobe")))displays++;
                }
            }
            getLogger().info("Gallery machines="+machines+" merchants="+vendors+" wardrobe="+displays);
        });
    }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        var player = event.getPlayer();
        if (!player.getWorld().getName().equals(WORLD)) return;
        var location = player.getLocation();
        if (location.getY()<60 || !location.getBlock().isPassable()
            || !location.clone().add(0,1,0).getBlock().isPassable()) {
            player.teleport(player.getWorld().getSpawnLocation());
        }
    }
    @EventHandler public void onMerchant(PlayerInteractEntityEvent event) {
        String kind=event.getRightClicked().getPersistentDataContainer().get(vendor,PersistentDataType.STRING);
        if(!"casino".equals(kind))return;
        event.setCancelled(true);
        if(event.getHand()!=EquipmentSlot.HAND)return;
        var player=event.getPlayer();
        if(kind.equals("casino")){
            var guide=new VendorMenu(player.getUniqueId(),kind);
            guide.inventory=Bukkit.createInventory(guide,27,Component.text("카지노 안내"));
            guide.inventory.setItem(10,guideItem(Material.GOLD_NUGGET,"토큰 발급기","카지노 서쪽에서 토큰을 발급받으세요."));
            guide.inventory.setItem(12,guideItem(Material.COMPASS,"겨울 룰렛","토큰을 들고 룰렛 기계를 우클릭하세요."));
            guide.inventory.setItem(14,guideItem(Material.SADDLE,"경마","토큰을 들고 경마 기계를 우클릭하세요."));
            guide.inventory.setItem(16,guideItem(Material.QUARTZ,"주사위","토큰을 들고 주사위 기계를 우클릭하세요."));
            player.openInventory(guide.inventory);
            return;
        }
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
        Bukkit.getScheduler().runTask(this,()->{
            if(p.getOpenInventory().getTopInventory().getHolder()!=menu)return;
            if(slot==15)p.performCommand(menu.kind.equals("title")?"칭호":"치장");
            else buy(p,menu.kind);
        });
    }

    @EventHandler public void onDrag(InventoryDragEvent event) {
        if(event.getView().getTopInventory().getHolder() instanceof VendorMenu)event.setCancelled(true);
    }

    private ItemStack guideItem(Material material,String title,String lore) {
        var item=new ItemStack(material);
        item.editMeta(meta->{
            meta.displayName(Component.text(title,NamedTextColor.GOLD));
            meta.lore(List.of(Component.text(lore)));
        });
        return item;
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
        } catch(ReflectiveOperationException ex){getLogger().warning(ex.toString());return null;}
    }

    private static void fill(World w,int x0,int y0,int z0,int x1,int y1,int z1,Material material) {
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)for(int y=y0;y<=y1;y++)set(w,x,y,z,material);
    }

    private static void set(World w,int x,int y,int z,Material material) {
        w.getBlockAt(x,y,z).setType(material,false);
    }

    private static final class VendorMenu implements InventoryHolder {
        final UUID owner;
        final String kind;
        Inventory inventory;
        VendorMenu(UUID owner,String kind){this.owner=owner;this.kind=kind;}
        @Override public Inventory getInventory(){return inventory;}
    }
}



