package kr.xmas.winternpc;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import kr.xmas.winternpc.NpcStore.Action;
import kr.xmas.winternpc.NpcStore.Npc;
import kr.xmas.winternpc.NpcStore.Spot;

final class NpcCommands {
    private static final Set<String> OPTIONS = Set.of("기능", "상점", "스킨", "바라보기", "위치");
    private static final List<String> EDITS = List.of("목적지", "이름", "위치", "기능", "상점", "스킨", "바라보기");
    private static final Pattern TOKEN = Pattern.compile("\"([^\"]*)\"|([^\\s\"]+)|(\"[^\"]*$)");
    private static final Pattern ACCOUNT = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private record Word(String text, boolean quoted) {}

    private final WinterNPC plugin;
    private final NpcStore store;

    NpcCommands(WinterNPC plugin, NpcStore store) {
        this.plugin = plugin;
        this.store = store;
    }

    void register(Commands registrar) {
        var root = Commands.literal("엔피씨")
                .requires(source -> source.getSender().hasPermission("winternpc.admin"))
                .executes(ctx -> help(ctx.getSource().getSender()));
        root.then(Commands.literal("목록").executes(ctx -> list(ctx.getSource().getSender())));
        for (String operation : List.of("생성", "삭제", "수정", "스킨")) {
            root.then(branch(operation));
        }
        Set<String> registered = registrar.register(root.build(), "WinterNPC 관리", List.of("wnpc"));
        plugin.getLogger().info("등록된 NPC 명령어 " + String.join(", ", registered));
    }

    private LiteralArgumentBuilder<CommandSourceStack> branch(String operation) {
        return Commands.literal(operation)
                .executes(ctx -> help(ctx.getSource().getSender()))
                .then(Commands.argument("입력", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> {
                            String prefix = NpcStore.key(builder.getRemaining());
                            for (String candidate : suggestions(operation)) {
                                if (NpcStore.key(candidate).startsWith(prefix)) builder.suggest(candidate);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> execute(ctx.getSource().getSender(), operation,
                                StringArgumentType.getString(ctx, "입력"))));
    }

    private List<String> suggestions(String operation) {
        List<String> result = new ArrayList<>();
        if (operation.equals("생성")) return result;
        for (Npc npc : store.all()) {
            String name = npc.name();
            result.add(name);
            if (operation.equals("스킨")) result.add(name + " 기본");
            if (!operation.equals("수정")) continue;
            for (String field : EDITS) result.add(name + " " + field);
            for (String value : List.of("현재", "정면")) result.add(name + " 위치 " + value);
            for (String value : List.of("켜기", "끄기")) result.add(name + " 바라보기 " + value);
            for (String value : List.of("이동", "상점", "수리", "이동,상점", "없음")) result.add(name + " 기능 " + value);
            result.add(name + " 상점 없음");
            result.add(name + " 목적지 없음");
            MultiverseSpawns.names(plugin).forEach(world -> result.add(name + " 목적지 " + world));
            result.add(name + " 스킨 기본");
        }
        return result;
    }

    private int help(CommandSender sender) {
        sender.sendMessage("/엔피씨 생성 <이름> [기능 이동,상점,수리] [상점 이름] [스킨 닉네임] [바라보기 켜기|끄기] [위치 현재|정면]");
        sender.sendMessage("/엔피씨 목록 | 삭제 <이름> | 수정 <이름> <항목> [값] | 스킨 <이름> <닉네임>");
        return 1;
    }

    private int list(CommandSender sender) {
        if (store.all().isEmpty()) sender.sendMessage("생성된 NPC가 없습니다.");
        else store.all().forEach(npc -> sender.sendMessage(npc.name()));
        return 1;
    }

    private int execute(CommandSender sender, String operation, String text) {
        try {
            List<Word> words = tokenize(text);
            return switch (operation) {
                case "생성" -> create(sender, words);
                case "삭제" -> delete(sender, words);
                case "수정", "스킨" -> edit(sender, operation, words);
                default -> 0;
            };
        } catch (IllegalArgumentException error) {
            sender.sendMessage(error.getMessage());
            return 0;
        }
    }

    private int create(CommandSender sender, List<Word> words) {
        Player player = player(sender);
        int option = 0;
        // The first token is always part of the name, including names used as keywords.
        while (option < words.size() && (option == 0 || !isOption(words.get(option)))) option++;
        String name = name(join(words, 0, option));
        requireUnique(name, null);
        Set<String> seen = new HashSet<>();
        EnumSet<Action> actions = EnumSet.noneOf(Action.class);
        String shop = null;
        String skin = null;
        boolean looking = false;
        boolean inFront = false;
        for (int index = option; index < words.size();) {
            String field = words.get(index++).text();
            if (!seen.add(field)) throw new IllegalArgumentException("같은 설정을 두 번 지정할 수 없습니다: " + field);
            int end = index;
            while (end < words.size()) {
                Word next = words.get(end);
                boolean shopAction = field.equals("기능") && next.text().equals("상점")
                        && (end == index || words.get(end - 1).text().endsWith(","));
                if (isOption(next) && !shopAction) break;
                end++;
            }
            String value = join(words, index, end);
            switch (field) {
                case "기능" -> actions.addAll(actions(value));
                case "상점" -> shop = name(value);
                case "스킨" -> skin = account(value);
                case "바라보기" -> looking = looking(value);
                case "위치" -> inFront = inFront(value);
                default -> throw new IllegalArgumentException("알 수 없는 생성 옵션: " + field);
            }
            index = end;
        }
        if (shop != null) actions.add(Action.SHOP);
        Npc npc = new Npc(UUID.randomUUID(), name, Spot.at(player.getLocation(), inFront), looking, null, actions, shop, null);
        if (!plugin.save(npc, false, sender)) return 0;
        sender.sendMessage(name + " NPC를 생성했습니다.");
        if (skin != null) plugin.changeSkin(npc, skin, sender);
        return 1;
    }

    private int delete(CommandSender sender, List<Word> words) {
        Npc npc = find(join(words, 0, words.size()));
        if (!plugin.save(npc, true, sender)) return 0;
        sender.sendMessage(npc.name() + " NPC를 삭제했습니다.");
        return 1;
    }

    private int edit(CommandSender sender, String operation, List<Word> words) {
        // Match the longest existing NPC name before the field to support names with spaces.
        for (int index = words.size() - 1; index > 0; index--) {
            String field = operation.equals("스킨") ? "스킨" : words.get(index).text();
            if (!EDITS.contains(field)) continue;
            Npc npc = store.find(join(words, 0, index));
            if (npc == null) continue;
            String value = join(words, index + (operation.equals("스킨") ? 0 : 1), words.size());
            if (field.equals("스킨")) {
                plugin.changeSkin(npc, value.equals("기본") ? null : account(value), sender);
                return 1;
            }
            Npc changed = switch (field) {
                case "이름" -> {
                    String name = name(value);
                    requireUnique(name, npc.id());
                    yield npc.named(name);
                }
                case "위치" -> npc.moved(Spot.at(player(sender).getLocation(), inFront(value)));
                case "기능" -> {
                    Set<Action> actions = actions(value);
                    yield npc.configured(actions, actions.contains(Action.SHOP) ? npc.shop() : null);
                }
                case "상점" -> {
                    EnumSet<Action> actions = EnumSet.noneOf(Action.class);
                    actions.addAll(npc.actions());
                    if (value.equals("없음")) {
                        actions.remove(Action.SHOP);
                        yield npc.configured(actions, null);
                    }
                    actions.add(Action.SHOP);
                    yield npc.configured(actions, name(value));
                }
                case "목적지" -> {
                    if (value.equals("없음")) yield npc.destination(null);
                    String world = MultiverseSpawns.worldName(plugin, value);
                    if (world == null) throw new IllegalArgumentException("Multiverse-Core에 등록된 월드 이름이나 별칭을 입력하세요.");
                    yield npc.destination(world);
                }
                case "바라보기" -> npc.looking(looking(value));
                default -> throw new IllegalArgumentException("수정 항목을 확인하세요.");
            };
            if (!plugin.save(changed, false, sender)) return 0;
            sender.sendMessage(changed.name() + " NPC를 수정했습니다.");
            return 1;
        }
        throw new IllegalArgumentException("NPC 이름과 수정 항목을 확인하세요. /엔피씨 목록으로 이름을 확인할 수 있습니다.");
    }

    private Npc find(String name) {
        Npc npc = store.find(name);
        if (npc == null) throw new IllegalArgumentException("NPC를 찾을 수 없습니다: " + name);
        return npc;
    }

    private void requireUnique(String name, UUID current) {
        Npc existing = store.find(name);
        if (existing != null && !existing.id().equals(current)) {
            throw new IllegalArgumentException("이미 같은 이름의 NPC가 있습니다: " + name);
        }
    }

    private static Player player(CommandSender sender) {
        if (sender instanceof Player player) return player;
        throw new IllegalArgumentException("위치 지정은 게임 안에서 실행하세요.");
    }

    private static String name(String value) {
        String name = value.strip().replaceAll("\\s+", " ");
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 48) {
            throw new IllegalArgumentException("이름은 1~48자로 입력하세요.");
        }
        return name;
    }

    private static String account(String value) {
        if (!ACCOUNT.matcher(value).matches()) throw new IllegalArgumentException("마인크래프트 닉네임을 확인하세요.");
        return value;
    }

    private static boolean inFront(String value) {
        return switch (value) {
            case "", "현재" -> false;
            case "정면" -> true;
            default -> throw new IllegalArgumentException("위치는 현재 또는 정면으로 지정하세요.");
        };
    }

    private static boolean looking(String value) {
        return switch (value) {
            case "켜기" -> true;
            case "끄기" -> false;
            default -> throw new IllegalArgumentException("바라보기 뒤에 켜기 또는 끄기를 입력하세요.");
        };
    }

    private static Set<Action> actions(String value) {
        EnumSet<Action> result = EnumSet.noneOf(Action.class);
        if (value.equals("없음")) return result;
        for (String part : value.split(",", -1)) {
            switch (part.strip()) {
                case "이동" -> result.add(Action.TRAVEL);
                case "상점" -> result.add(Action.SHOP);
                case "수리" -> result.add(Action.REPAIR);
                default -> throw new IllegalArgumentException("기능은 이동, 상점, 수리 또는 없음으로 입력하세요. 여러 기능은 쉼표로 구분합니다.");
            }
        }
        return result;
    }

    private static boolean isOption(Word word) {
        return !word.quoted() && OPTIONS.contains(word.text());
    }

    private static String join(List<Word> words, int from, int to) {
        return String.join(" ", words.subList(from, to).stream().map(Word::text).toList());
    }

    private static List<Word> tokenize(String text) {
        List<Word> result = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(text);
        while (matcher.find()) {
            if (matcher.group(3) != null) throw new IllegalArgumentException("닫는 따옴표가 필요합니다.");
            boolean quoted = matcher.group(1) != null;
            result.add(new Word(quoted ? matcher.group(1) : matcher.group(2), quoted));
        }
        return result;
    }
}
