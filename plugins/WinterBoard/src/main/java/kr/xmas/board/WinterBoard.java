package kr.xmas.board;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

public final class WinterBoard extends JavaPlugin implements Listener {
    private static final String CHANNEL = "winterboard:screen_v1";
    private static final String ADMIN = "winterboard.admin";
    private static final int CHUNK_BYTES = 24_000;
    private final Map<String, Board> boards = new LinkedHashMap<>();
    private final Map<UUID, Long> clients = new HashMap<>();
    private final Map<UUID, Long> lastRequest = new HashMap<>();
    private final ExecutorService downloads = Executors.newSingleThreadExecutor();
    private File registry;
    private record Anchor(UUID world, int x, int y, int z, int nx, int nz) {}
    private final Map<UUID, Anchor> firstCorners = new HashMap<>();
    private final Map<UUID, Anchor> secondCorners = new HashMap<>();


    private static final class Board {
        final String id;
        final UUID world;
        final int x, y, z, nx, nz, w, h;
        String url = "";
        long rev, started;
        byte[] bytes;
        boolean loading;

        Board(String id, UUID world, int x, int y, int z, int nx, int nz, int w, int h) {
            this.id = id;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.nx = nx;
            this.nz = nz;
            this.w = w;
            this.h = h;
        }
        boolean covers(Block block, BlockFace face) {
            if (face == null || face.getModX() != nx || face.getModZ() != nz ||
                    !world.equals(block.getWorld().getUID())) return false;
            int dx = block.getX() - x, dz = block.getZ() - z, dy = block.getY() - y;
            int column = dx * nz - dz * nx;
            return dx * nx + dz * nz == 0 && column >= 0 && column < w && dy >= 0 && dy < h;
        }
        boolean near(Player p, double distance) {
            return world.equals(p.getWorld().getUID()) &&
                p.getLocation().distanceSquared(new Location(p.getWorld(),
                    x + .5 + nz * (w - 1) / 2.0, y + h / 2.0, z + .5 - nx * (w - 1) / 2.0)) <= distance * distance;
        }
    }

    @Override public void onEnable() {
        saveDefaultConfig();
        registry = new File(getDataFolder(), "boards.yml");
        var saved = YamlConfiguration.loadConfiguration(registry);
        for (String id : saved.getKeys(false)) {
            try {
                var node = Objects.requireNonNull(saved.getConfigurationSection(id));
                var b = new Board(UUID.fromString(id).toString(), UUID.fromString(node.getString("world")),
                    node.getInt("x"), node.getInt("y"), node.getInt("z"),
                    node.getInt("nx"), node.getInt("nz"), node.getInt("width"), node.getInt("height"));
                b.url = node.getString("url", "");
                b.rev = node.getLong("revision");
                if (node.getBoolean("playing") && b.rev > 0) {
                    try (var input = Files.newInputStream(gif(b, b.rev))) {
                        byte[] bytes = input.readNBytes(Gif.MAX_BYTES + 1);
                        Gif.decode(bytes);
                        b.bytes = bytes;
                        b.started = System.currentTimeMillis();
                    } catch (IOException e) {
                        getLogger().warning("GIF 캐시를 불러올 수 없습니다. " + id);
                    }
                }
                boards.put(b.id, b);
            } catch (Exception e) {
                getLogger().warning("전광판 데이터를 불러올 수 없습니다. " + id);
            }
        }
        getServer().getMessenger().registerOutgoingPluginChannel(this, CHANNEL);
        getServer().getMessenger().registerIncomingPluginChannel(this, CHANNEL, (channel, p, data) -> receive(p, data));
        getServer().getPluginManager().registerEvents(this, this);
    }
    @Override public void onDisable() { downloads.shutdownNow(); }
    private Path gif(Board b, long revision) {
        return getDataFolder().toPath().resolve(b.id + "-" + revision + ".gif");
    }
    private void deleteGif(Board b, long revision) {
        try { if (revision > 0) Files.deleteIfExists(gif(b, revision)); }
        catch (IOException e) { getLogger().warning("이전 GIF 캐시를 삭제하지 못했습니다."); }
    }
    private void save() throws IOException {
        var yaml = new YamlConfiguration();
        for (Board b : boards.values()) {
            var n = yaml.createSection(b.id);
            n.set("world", b.world.toString());
            n.set("x", b.x); n.set("y", b.y); n.set("z", b.z);
            n.set("nx", b.nx); n.set("nz", b.nz);
            n.set("width", b.w); n.set("height", b.h);
            n.set("url", b.url); n.set("revision", b.rev); n.set("playing", b.started > 0);
        }
        Path temporary = registry.toPath().resolveSibling("boards.tmp");
        yaml.save(temporary.toFile());
        Files.move(temporary, registry.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static final String USAGE = "/전광판 선택1 · 선택2 · 설치 · 취소 · 목록 · 설정 <번호> · 제거 [번호]";

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        if (!p.hasPermission(ADMIN)) { p.sendMessage("전광판 관리 권한이 없습니다."); return true; }
        if (args.length == 0) { p.sendMessage(USAGE); return true; }
        String action = args[0];
        if (action.equals("취소") && args.length == 1) {
            firstCorners.remove(p.getUniqueId()); secondCorners.remove(p.getUniqueId());
            p.sendMessage("전광판 영역 선택을 취소했습니다."); return true;
        }
        if (action.equals("목록") && args.length == 1) {
            if (boards.isEmpty()) p.sendMessage("설치된 전광판이 없습니다.");
            int number = 0;
            for (Board board : boards.values()) {
                int n = ++number;
                p.sendMessage(net.kyori.adventure.text.Component.text(n + ". " + board.w + "×" + board.h
                        + " · " + board.x + ", " + board.y + ", " + board.z + " [설정]")
                        .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/전광판 설정 " + board.id)));
            }
            return true;
        }
        if ((action.equals("설정") || action.equals("제거")) && args.length == 2) {
            Board board = byIdentifier(args[1]);
            if (board == null) { p.sendMessage("해당 전광판이 없습니다. /전광판 목록을 확인해 주세요."); return true; }
            if (action.equals("설정")) open(p, board); else remove(p, board);
            return true;
        }
        if (action.equals("설치") && args.length == 1) {
            Anchor a = firstCorners.get(p.getUniqueId()), b = secondCorners.get(p.getUniqueId());
            if (a == null || b == null) {
                p.sendMessage("첫 모서리의 앞면을 보고 /전광판 선택1, 반대 모서리를 보고 /전광판 선택2를 입력해 주세요."); return true;
            }
            if (!a.world.equals(b.world) || !a.world.equals(p.getWorld().getUID())) {
                p.sendMessage("같은 월드에서 두 모서리를 선택하고 설치해 주세요."); return true;
            }
            try {
                if (install(p, SelectionRegion.between(a.x, a.y, a.z, b.x, b.y, b.z, a.nx, a.nz))) {
                    firstCorners.remove(p.getUniqueId()); secondCorners.remove(p.getUniqueId());
                }
            } catch (IllegalArgumentException error) { p.sendMessage(error.getMessage()); }
            return true;
        }
        boolean select = (action.equals("선택1") || action.equals("선택2")) && args.length == 1;
        boolean legacy = action.equals("설치") && args.length == 3;
        boolean removeLook = action.equals("제거") && args.length == 1;
        if (!select && !legacy && !removeLook) { p.sendMessage(USAGE); return true; }
        var hit = p.rayTraceBlocks(6);
        if (hit == null || hit.getHitBlock() == null || hit.getHitBlockFace() == null) {
            p.sendMessage("6블록 이내의 모서리 블록을 바라봐 주세요. 블록은 선택 후 치워도 됩니다."); return true;
        }
        Block block = hit.getHitBlock(); BlockFace face = hit.getHitBlockFace();
        if (action.equals("선택2")) {
            Anchor a = firstCorners.get(p.getUniqueId());
            if (a == null) { p.sendMessage("먼저 /전광판 선택1을 입력해 주세요."); return true; }
            if (!a.world.equals(p.getWorld().getUID())) { p.sendMessage("첫 번째 모서리와 같은 월드에서 선택해 주세요."); return true; }
            try {
                SelectionRegion region = SelectionRegion.between(a.x, a.y, a.z, block.getX(), block.getY(), block.getZ(), a.nx, a.nz);
                secondCorners.put(p.getUniqueId(), new Anchor(a.world, block.getX(), block.getY(), block.getZ(), a.nx, a.nz));
                p.sendMessage("두 번째 모서리 선택 완료 · " + region.width() + "×" + region.height() + "블록. /전광판 설치로 확정하세요.");
            } catch (IllegalArgumentException error) { p.sendMessage(error.getMessage()); }
            return true;
        }
        if (face.getModY() != 0) { p.sendMessage("모서리 블록의 옆면을 바라봐 주세요. 첫 선택의 앞면 방향으로 화면이 표시됩니다."); return true; }
        if (action.equals("선택1")) {
            firstCorners.put(p.getUniqueId(), new Anchor(p.getWorld().getUID(), block.getX(), block.getY(), block.getZ(), face.getModX(), face.getModZ()));
            secondCorners.remove(p.getUniqueId());
            p.sendMessage("첫 번째 모서리 선택 완료 · " + block.getX() + ", " + block.getY() + ", " + block.getZ()
                    + ". 같은 평면의 반대 모서리를 보고 /전광판 선택2를 입력하세요. 선택 순서는 자유입니다.");
        } else if (removeLook) {
            Board board = find(block, face);
            if (board == null) p.sendMessage("이 위치에 전광판이 없습니다. /전광판 목록에서 번호를 확인해 제거할 수 있습니다.");
            else remove(p, board);
        } else {
            try {
                int w = Integer.parseInt(args[1]), h = Integer.parseInt(args[2]);
                if (w < 1 || w > 16 || h < 1 || h > 16) throw new NumberFormatException();
                install(p, new SelectionRegion(block.getX(), block.getY(), block.getZ(), face.getModX(), face.getModZ(), w, h));
            } catch (NumberFormatException error) { p.sendMessage("가로와 세로에 각각 1~16 블록을 입력해 주세요."); }
        }
        return true;
    }
    private Board byIdentifier(String identifier) {
        Board exact = boards.get(identifier);
        if (exact != null) return exact;
        try {
            int n = Integer.parseInt(identifier);
            return n > 0 && n <= boards.size() ? new ArrayList<>(boards.values()).get(n - 1) : null;
        } catch (NumberFormatException error) { return null; }
    }
    private boolean install(Player p, SelectionRegion region) {
        if (boards.size() >= 8) { p.sendMessage("서버당 전광판은 최대 8개까지 설치할 수 있습니다."); return false; }
        World world = p.getWorld();
        if (region.y() < world.getMinHeight() || region.y() + region.height() > world.getMaxHeight()) {
            p.sendMessage("전광판 영역이 월드 높이 범위를 벗어납니다."); return false;
        }
        BlockFace face = region.nx() == 1 ? BlockFace.EAST : region.nx() == -1 ? BlockFace.WEST
                : region.nz() == 1 ? BlockFace.SOUTH : BlockFace.NORTH;
        for (int row = 0; row < region.height(); row++) for (int col = 0; col < region.width(); col++) {
            Block cell = world.getBlockAt(region.x() + region.nz() * col, region.y() + row, region.z() - region.nx() * col);
            if (find(cell, face) != null) { p.sendMessage("기존 전광판과 같은 면에서 겹치는 영역입니다."); return false; }
        }
        Board board = new Board(UUID.randomUUID().toString(), world.getUID(), region.x(), region.y(), region.z(),
                region.nx(), region.nz(), region.width(), region.height());
        boards.put(board.id, board);
        try { save(); } catch (IOException error) {
            boards.remove(board.id); p.sendMessage("전광판 설정을 저장하지 못했습니다."); return false;
        }
        syncAll(); p.sendMessage("전광판 " + board.w + "×" + board.h + " 설치 완료. /전광판 목록에서 설정을 열 수 있습니다. 벽은 없어도 됩니다.");
        return true;
    }
    private void remove(Player p, Board board) {
        // Preserve listing order if persistence fails.
        var previous = new LinkedHashMap<>(boards);
        boards.remove(board.id);
        try { save(); } catch (IOException error) {
            boards.clear(); boards.putAll(previous); p.sendMessage("전광판 설정을 저장하지 못했습니다."); return;
        }
        deleteGif(board, board.rev); syncAll(); p.sendMessage("전광판을 제거했습니다.");
    }
    private void open(Player p, Board board) {
        if (!board.near(p, 64)) { p.sendMessage("해당 전광판과 같은 월드의 64블록 이내에서 설정해 주세요."); return; }
        if (!clients.containsKey(p.getUniqueId())) { p.sendMessage("설정에 WinterBoard Fabric 클라이언트 모드가 필요합니다."); return; }
        send(p, out -> { out.writeByte(2); out.writeUTF(board.id); out.writeUTF(board.url); });
    }
    @Override public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        if (!s.hasPermission(ADMIN)) return List.of();
        if (args.length == 1) return List.of("선택1", "선택2", "설치", "취소", "목록", "설정", "제거").stream()
                .filter(v -> v.startsWith(args[0])).toList();
        if (args.length == 2 && (args[0].equals("설정") || args[0].equals("제거")))
            return java.util.stream.IntStream.rangeClosed(1, boards.size()).mapToObj(Integer::toString)
                    .filter(v -> v.startsWith(args[1])).toList();
        return List.of();
    }
    private Board find(Block block, BlockFace face) {
        return boards.values().stream().filter(b -> b.covers(block, face)).findFirst().orElse(null);
    }
    @EventHandler public void click(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK ||
                e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null || !p.hasPermission(ADMIN)) return;
        Board b = find(e.getClickedBlock(), e.getBlockFace());
        if (b == null) return;
        if (!clients.containsKey(p.getUniqueId())) {
            p.sendMessage("전광판 설정에 WinterBoard Fabric 클라이언트 모드가 필요합니다.");
            return;
        }
        e.setCancelled(true);
        send(p, out -> { out.writeByte(2); out.writeUTF(b.id); out.writeUTF(b.url); });
    }
    @EventHandler public void changeWorld(PlayerChangedWorldEvent e) { sync(e.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent e) {
        clients.remove(e.getPlayer().getUniqueId());
        lastRequest.remove(e.getPlayer().getUniqueId());
        firstCorners.remove(e.getPlayer().getUniqueId()); secondCorners.remove(e.getPlayer().getUniqueId());
    }

    private void receive(Player p, byte[] data) {
        if (data.length < 1 || data.length > 8192) return;
        try (var in = new DataInputStream(new ByteArrayInputStream(data))) {
            int action = in.readUnsignedByte();
            if (action == 1) {
                long now = System.currentTimeMillis();
                if (now - clients.getOrDefault(p.getUniqueId(), 0L) >= 1_000) {
                    clients.put(p.getUniqueId(), now);
                    sync(p);
                }
                return;
            }
            if (!clients.containsKey(p.getUniqueId())) return;
            Board b = boards.get(in.readUTF());
            if (b == null || !b.near(p, 64)) return;
            if (action == 4) {
                long revision = in.readLong();
                long now = System.currentTimeMillis();
                if (revision != b.rev || b.started == 0 || b.bytes == null ||
                        now - lastRequest.getOrDefault(p.getUniqueId(), 0L) < 500) return;
                lastRequest.put(p.getUniqueId(), now);
                for (int offset = 0; offset < b.bytes.length; offset += CHUNK_BYTES) {
                    int from = offset, length = Math.min(CHUNK_BYTES, b.bytes.length - offset);
                    send(p, out -> {
                        out.writeByte(3); out.writeUTF(b.id); out.writeLong(revision);
                        out.writeInt(b.bytes.length); out.writeInt(from); out.write(b.bytes, from, length);
                    });
                }
                return;
            }
            if (!p.hasPermission(ADMIN) || !b.near(p, 18)) return;
            if (action == 2) play(p, b, in.readUTF().strip());
            if (action == 3) {
                if (b.loading) { status(p, b, "GIF 확인이 끝난 뒤 정지할 수 있습니다."); return; }
                long started = b.started;
                b.started = 0;
                try { save(); }
                catch (IOException e) {
                    b.started = started;
                    status(p, b, "전광판 설정을 저장하지 못했습니다.");
                    return;
                }
                syncAll();
                status(p, b, "정지했습니다.");
            }
        } catch (IOException ignored) {}
    }

    private void play(Player p, Board b, String url) {
        if (b.loading) { status(p, b, "GIF를 확인하고 있습니다."); return; }
        var hosts = getConfig().getStringList("allowed-hosts");
        URI uri;
        try {
            uri = URI.create(url);
            if (url.length() > 2048 || !"https".equalsIgnoreCase(uri.getScheme()) ||
                    uri.getHost() == null || uri.getUserInfo() != null ||
                    (uri.getPort() != -1 && uri.getPort() != 443) ||
                    hosts.stream().noneMatch(uri.getHost()::equalsIgnoreCase))
                throw new IllegalArgumentException();
        } catch (IllegalArgumentException e) {
            status(p, b, "허용된 호스트의 HTTPS GIF 직접 링크를 넣어 주세요.");
            return;
        }
        b.loading = true;
        status(p, b, "GIF를 확인하고 있습니다…");
        downloads.execute(() -> {
            try {
                byte[] data = download(uri);
                Gif.decode(data);
                Bukkit.getScheduler().runTask(this, () -> finish(p, b, url, data));
            } catch (Exception e) {
                if (isEnabled()) Bukkit.getScheduler().runTask(this, () -> {
                    b.loading = false;
                    status(p, b, "GIF를 열 수 없습니다. 직접 링크와 파일 크기를 확인해 주세요.");
                });
            }
        });
    }
    private static byte[] download(URI uri) throws IOException {
        for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
            byte[] a = address.getAddress();
            if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress() ||
                    address.isSiteLocalAddress() || address.isMulticastAddress() ||
                    (a.length == 16 && (a[0] & 254) == 252) ||
                    (a.length == 4 && (a[0] == 0 || (a[0] == 100 && (a[1] & 192) == 64))))
                throw new IOException("Non-public host");
        }
        var connection = (HttpsURLConnection) uri.toURL().openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        try {
            if (connection.getResponseCode() != 200 || connection.getContentLengthLong() > Gif.MAX_BYTES)
                throw new IOException("Download rejected");
            try (var input = connection.getInputStream(); var output = new ByteArrayOutputStream()) {
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                byte[] chunk = new byte[8192];
                for (int length; (length = input.read(chunk)) != -1;) {
                    if (output.size() + length > Gif.MAX_BYTES || System.nanoTime() > deadline)
                        throw new IOException("Download limit");
                    output.write(chunk, 0, length);
                }
                return output.toByteArray();
            }
        } finally { connection.disconnect(); }
    }
    private void finish(Player p, Board b, String url, byte[] data) {
        b.loading = false;
        if (boards.get(b.id) != b) return;
        byte[] old = b.bytes;
        long oldRev = b.rev, oldStart = b.started;
        String oldUrl = b.url;
        long started = System.currentTimeMillis();
        long revision = Math.max(oldRev + 1, started);
        try {
            Files.write(gif(b, revision), data);
            b.bytes = data;
            b.url = url;
            b.started = started;
            b.rev = revision;
            save();
        } catch (IOException e) {
            b.bytes = old; b.url = oldUrl; b.rev = oldRev; b.started = oldStart;
            deleteGif(b, revision);
            status(p, b, "전광판 설정을 저장하지 못했습니다.");
            return;
        }
        deleteGif(b, oldRev);
        syncAll();
        status(p, b, "재생을 시작했습니다.");
    }
    private void status(Player p, Board b, String msg) {
        if (p.isOnline()) send(p, out -> { out.writeByte(4); out.writeUTF(b.id); out.writeUTF(msg); });
    }
    private void syncAll() { for (Player p : Bukkit.getOnlinePlayers()) sync(p); }
    private void sync(Player p) {
        if (!clients.containsKey(p.getUniqueId())) return;
        var active = boards.values().stream().filter(b -> b.world.equals(p.getWorld().getUID()) && b.started > 0).toList();
        send(p, out -> {
            out.writeByte(1); out.writeByte(active.size());
            for (Board b : active) {
                out.writeUTF(b.id); out.writeLong(b.rev); out.writeLong(System.currentTimeMillis() - b.started);
                out.writeInt(b.x); out.writeInt(b.y); out.writeInt(b.z);
                out.writeByte(b.nx); out.writeByte(b.nz); out.writeByte(b.w); out.writeByte(b.h);
            }
        });
    }
    @FunctionalInterface private interface Packet { void write(DataOutputStream out) throws IOException; }
    private void send(Player p, Packet packet) {
        try (var bytes = new ByteArrayOutputStream(); var out = new DataOutputStream(bytes)) {
            packet.write(out);
            p.sendPluginMessage(this, CHANNEL, bytes.toByteArray());
        } catch (IOException e) { getLogger().warning("전광판 패킷을 만들 수 없습니다."); }
    }
}
