package kr.xmas.identity;

import dev.lone.itemsadder.api.CustomStack;
import dev.lone.itemsadder.api.ItemsAdder;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.*;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.command.brigadier.*;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.io.IOException;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.*;

public final class WinterIdentity extends JavaPlugin implements Listener {
    private NicknameStore store;
    private Cosmetics cosmetics;
    private NamespacedKey received;
    private final Map<UUID,TextDisplay> tags = new HashMap<>();
    private final Map<Team,Team.OptionStatus> changedTeams = new HashMap<>();
    private final Set<Team> ownTeams = new HashSet<>();
    private final Set<UUID> warned = new HashSet<>();

    @Override public void onEnable() {
        saveDefaultConfig();
        received = new NamespacedKey(this,"welcome_received_v1");
        try { store = new NicknameStore(getDataFolder().toPath().resolve("nicknames.yml")); }
        catch (Exception e) { getLogger().log(java.util.logging.Level.SEVERE,"닉네임 기록을 읽지 못했습니다.",e); getServer().getPluginManager().disablePlugin(this); return; }
        cosmetics = new Cosmetics(this);
        getServer().getPluginManager().registerEvents(this,this);
        getServer().getPluginManager().registerEvents(cosmetics,this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register("칭호", "보유한 칭호를 장착하거나 해제합니다", (source, args) -> {
                if (source.getSender() instanceof Player player) cosmetics.showTitles(player, null);
            });
            event.registrar().register("칭호지급", "칭호 상자와 닉네임 색상 변경권 지급", new BasicCommand() {
                public String permission() { return "winteridentity.cosmetics.admin"; }
                public void execute(CommandSourceStack source, String[] args) {
                    if (!source.getSender().hasPermission(permission())) return;
                    if (source.getSender() instanceof Player player) cosmetics.give(player, args.length == 1 ? args[0] : "");
                }
                public Collection<String> suggest(CommandSourceStack source, String[] args) {
                    if (args.length != 1) return List.of();
                    return List.of("칭호상자", "색상변경권").stream().filter(value -> value.startsWith(args[0])).toList();
                }
            });
            event.registrar().register("닉네임", "한글 닉네임 등록과 확인", new BasicCommand() {
                public void execute(CommandSourceStack source,String[] args) {
                    if (!(source.getSender() instanceof Player player)) return;
                    if (args.length == 0) { if (store.name(player.getUniqueId()) == null) prompt(player); else player.sendMessage("등록한 닉네임 " + nickname(player.getUniqueId())); }
                    else if (args.length == 1) register(player,args[0]);
                    else player.sendMessage("/닉네임 <이름>");
                }
            });
            event.registrar().register("보급수령", "미수령 첫 접속 보상 받기", new BasicCommand() {
                public void execute(CommandSourceStack source,String[] args) {
                    if (source.getSender() instanceof Player player) claim(player,true);
                }
            });
            event.registrar().register("tp", "한글 닉네임을 지원하는 관리자 이동", new BasicCommand() {
                public String permission() { return "minecraft.command.teleport"; }
                public void execute(CommandSourceStack source,String[] args) {
                    if (!source.getSender().hasPermission(permission())) return;
                    String[] translated=args.clone();
                    for(int i=0;i<translated.length;i++) {
                        UUID id=resolve(translated[i]);
                        if(id!=null) { Player target=Bukkit.getPlayer(id); if(target==null) {source.getSender().sendMessage("접속 중인 플레이어를 입력하세요.");return;} translated[i]=target.getName(); }
                    }
                    Bukkit.dispatchCommand(source.getSender(),"minecraft:teleport " + String.join(" ",translated));
                }
                public Collection<String> suggest(CommandSourceStack source,String[] args) {
                    if(!source.getSender().hasPermission(permission()))return List.of();
                    String prefix=args.length==0?"":args[args.length-1];
                    return onlineNames().stream().filter(n->n.startsWith(prefix)).toList();
                }
            });
        });
        Bukkit.getOnlinePlayers().forEach(this::prepare);
        Bukkit.getScheduler().runTaskTimer(this,this::updateTags,2,2);
        Bukkit.getScheduler().runTaskTimer(this,() -> Bukkit.getOnlinePlayers().forEach(p -> claim(p,false)),100,100);
    }

    // Methods used by the TPA and money bridges; UUID remains the account key.
    public UUID resolve(String input) { return store.resolve(input); }
    public String nickname(UUID id) {
        String name=store.name(id);
        if(name!=null)return name;
        var offline=Bukkit.getOfflinePlayer(id);
        return offline.getName()==null?id.toString():offline.getName();
    }
    public List<String> onlineNames() {
        return Bukkit.getOnlinePlayers().stream().map(p->nickname(p.getUniqueId())).sorted().toList();
    }
    public List<String> registeredNames() { return store.names(); }

    @EventHandler public void join(PlayerJoinEvent event) {
        if(store.name(event.getPlayer().getUniqueId())!=null)event.joinMessage(Component.text(nickname(event.getPlayer().getUniqueId())+"님이 접속했습니다."));
        Bukkit.getScheduler().runTaskLater(this,() -> {if(event.getPlayer().isOnline())prepare(event.getPlayer());},20);
    }
    private void prepare(Player player) {
        if(store.name(player.getUniqueId())==null)prompt(player);
        else { apply(player); claim(player,false); }
    }
    private void prompt(Player player) {
        var action=DialogAction.customClick((response,audience)-> {
            if(!(audience instanceof Player sender)||!sender.getUniqueId().equals(player.getUniqueId()))return;
            String input=response.getText("nickname");
            Bukkit.getScheduler().runTask(this,()->{if(player.isOnline())register(player,input==null?"":input);});
        },ClickCallback.Options.builder().uses(ClickCallback.UNLIMITED_USES).build());
        var base=DialogBase.builder(Component.text("겨울 마을 닉네임 등록"))
            .body(List.of(DialogBody.plainMessage(Component.text("한글을 포함해 2~12자로 입력하세요. 등록 후 겨울 보급 상자 5개를 드립니다."))))
            .inputs(List.of(DialogInput.text("nickname",Component.text("한글 닉네임")).maxLength(12).build()))
            .pause(false).build();
        player.showDialog(Dialog.create(builder->builder.empty().base(base).type(DialogType.notice(ActionButton.create(Component.text("등록"),null,150,action)))));
    }
    private void register(Player player,String input) {
        if(store.name(player.getUniqueId())!=null) {player.sendMessage("이미 등록한 닉네임이 있습니다.");return;}
        try {
            String name=NicknameStore.clean(input);
            for(var offline:Bukkit.getOfflinePlayers()) {
                if(!offline.getUniqueId().equals(player.getUniqueId())&&name.equalsIgnoreCase(offline.getName()))throw new IllegalArgumentException("다른 계정명과 같은 닉네임은 사용할 수 없습니다.");
            }
            store.register(player.getUniqueId(),name);
            player.closeDialog();apply(player);player.sendMessage(name+" 닉네임으로 등록했습니다.");claim(player,true);
        } catch(IllegalArgumentException e) {player.sendMessage(e.getMessage()+" /닉네임 <이름>으로 다시 입력할 수 있습니다.");}
        catch(IOException e) {getLogger().log(java.util.logging.Level.WARNING,"닉네임 저장 실패",e);player.sendMessage("저장하지 못했습니다. 잠시 뒤 다시 시도해 주세요.");}
    }
    void apply(Player player) {
        player.displayName(cosmetics.chatName(player));
        var name = cosmetics.nickname(player);
        player.playerListName(name);
        TextDisplay tag = tags.get(player.getUniqueId());
        if (tag != null) tag.text(name);
    }
    @EventHandler public void chat(AsyncChatEvent event) {
        // displayName is an immutable component; no synchronous store access from the chat thread.
        event.renderer((player,name,message,viewer)->name.append(Component.text(" : ")).append(message));
    }

    public void claim(Player player,boolean explicit) {
        if(store.name(player.getUniqueId())==null) {if(explicit)player.sendMessage("닉네임을 먼저 등록해 주세요.");return;}
        var data=player.getPersistentDataContainer();
        if(data.has(received,PersistentDataType.BYTE)) {if(explicit)player.sendMessage("첫 접속 보상을 이미 받았습니다.");return;}
        if(!Bukkit.getPluginManager().isPluginEnabled("ItemsAdder") || !ItemsAdder.areItemsLoaded()) {if(explicit)player.sendMessage("보상 아이템을 준비 중입니다. 나중에 /보급수령을 입력하세요.");return;}
        CustomStack custom=CustomStack.getInstance(getConfig().getString("welcome-reward.item","wintervillage:supply_crate"));
        if(custom==null) {if(explicit)player.sendMessage("보상 아이템을 준비 중입니다. 나중에 /보급수령을 입력하세요.");return;}
        int count=getConfig().getInt("welcome-reward.count",5);
        if(count<1||count>64) {getLogger().warning("welcome-reward.count는 1~64여야 합니다.");return;}
        CustomStack scroll=CustomStack.getInstance(getConfig().getString("welcome-reward.return-scroll.item","wintervillage:return_scroll"));
        int scrollCount=getConfig().getInt("welcome-reward.return-scroll.count",5);
        if(scrollCount<1||scrollCount>64) {getLogger().warning("welcome-reward.return-scroll.count는 1~64여야 합니다.");return;}
        if(scroll==null) {if(explicit)player.sendMessage("마을 귀환권을 준비 중입니다. 나중에 /보급수령을 입력하세요.");return;}
        var reward=custom.getItemStack().clone();reward.setAmount(count);
        var returnScroll=scroll.getItemStack().clone();returnScroll.setAmount(scrollCount);
        var inventory=player.getInventory();
        var before=Arrays.stream(inventory.getStorageContents()).map(i->i==null?null:i.clone()).toArray(org.bukkit.inventory.ItemStack[]::new);
        if(!inventory.addItem(reward,returnScroll).isEmpty()) {
            inventory.setStorageContents(before);
            if(explicit||warned.add(player.getUniqueId()))player.sendMessage("인벤토리 공간을 확보한 뒤 /보급수령을 입력하세요.");
            return;
        }
        // Claim marker and inventory are saved together in the same player .dat file.
        data.set(received,PersistentDataType.BYTE,(byte)1);
        try {player.saveData();}
        catch(RuntimeException error) {
            inventory.setStorageContents(before);data.remove(received);
            getLogger().log(java.util.logging.Level.WARNING,"보상 저장 실패",error);return;
        }
        warned.remove(player.getUniqueId());player.sendMessage("겨울 보급 상자 "+count+"개와 마을 귀환권 "+scrollCount+"장을 받았습니다.");
    }

    private void updateTags() {
        for(Player owner:Bukkit.getOnlinePlayers()) {
            UUID id=owner.getUniqueId();
            if(store.name(id)==null||owner.isDead()||owner.getGameMode()==GameMode.SPECTATOR||owner.isInvisible()||owner.isSneaking()) {removeTag(id);continue;}
            var at=owner.getLocation().add(0,owner.getHeight()+.3,0);
            TextDisplay tag=tags.get(id);
            if(tag==null||!tag.isValid()||tag.getWorld()!=owner.getWorld()) {
                removeTag(id);
                tag=owner.getWorld().spawn(at,TextDisplay.class,t->{
                    t.text(cosmetics.nickname(owner));t.setBillboard(Display.Billboard.CENTER);
                    t.setSeeThrough(false);t.setShadowed(true);t.setPersistent(false);t.setTeleportDuration(2);t.setViewRange(.75f);
                });
                tags.put(id,tag);owner.hideEntity(this,tag);
            } else tag.teleport(at);
            for(Player viewer:Bukkit.getOnlinePlayers()) {
                var board=viewer.getScoreboard();
                Team team=board.getEntryTeam(owner.getName());
                if(team==null) {
                    team=board.getTeam("winter_nick");
                    if(team==null) {team=board.registerNewTeam("winter_nick");ownTeams.add(team);}
                    team.addEntry(owner.getName());
                }
                changedTeams.putIfAbsent(team,team.getOption(Team.Option.NAME_TAG_VISIBILITY));
                team.setOption(Team.Option.NAME_TAG_VISIBILITY,Team.OptionStatus.NEVER);
                if(viewer.equals(owner)||!viewer.canSee(owner)) viewer.hideEntity(this,tag);
                else viewer.showEntity(this,tag);
            }
        }
    }
    private void removeTag(UUID id) {var tag=tags.remove(id);if(tag!=null)tag.remove();}
    @EventHandler public void quit(PlayerQuitEvent event) {if(store.name(event.getPlayer().getUniqueId())!=null)event.quitMessage(Component.text(nickname(event.getPlayer().getUniqueId())+"님이 나갔습니다."));removeTag(event.getPlayer().getUniqueId());warned.remove(event.getPlayer().getUniqueId());}
    @Override public void onDisable() {
        tags.values().forEach(Entity::remove);tags.clear();
        changedTeams.forEach((team,old)->{try{team.setOption(Team.Option.NAME_TAG_VISIBILITY,old);}catch(IllegalStateException ignored){}});
        ownTeams.forEach(team->{try{team.unregister();}catch(IllegalStateException ignored){}});
        changedTeams.clear();ownTeams.clear();
        for(Player player:Bukkit.getOnlinePlayers()) {player.displayName(Component.text(player.getName()));player.playerListName(null);}
    }
}
