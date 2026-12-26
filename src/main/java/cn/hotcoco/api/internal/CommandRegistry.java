package cn.hotcoco.api.internal;

import cn.hotcoco.api.command.HotcocoCommand;
import cn.hotcoco.api.command.HotcocoCommands;
import cn.hotcoco.api.command.Registration;
import cn.hotcoco.api.ui.UiText;
import cn.hotcoco.api.ui.UiTone;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.logging.Level;
import java.util.regex.Pattern;

/** 只处理统一入口和帮助。所有业务逻辑仍交给注册它的插件。 */
final class CommandRegistry implements HotcocoCommands {
    private static final String HELP = "/hotcoco help";
    private static final Component TITLE = HelpMenu.header("Hotcoco · 帮助中心");
    private static final String DENIED = "功能不存在或没有权限，输入 /hotcoco help 查看可用指令。";
    private static final Pattern NAME = Pattern.compile("[a-zA-Z][a-zA-Z0-9_-]{0,31}");
    private final ConcurrentSkipListMap<String, CommandFeature> entries = new ConcurrentSkipListMap<>();
    private boolean closed;

    @Override public synchronized Registration register(Plugin owner, String feature, String description,
                                                        String permission, HotcocoCommand handler) {
        if (closed || !owner.isEnabled()) throw new IllegalStateException("插件未启用，无法注册指令");
        String name = feature.toLowerCase(Locale.ROOT);
        if (!NAME.matcher(feature).matches() || name.equals("help")) {
            throw new IllegalArgumentException("无效或保留的功能名 " + feature);
        }
        if (description.isBlank() || !permission.equals(permission.strip())) {
            throw new IllegalArgumentException("请填写指令描述并检查权限节点");
        }
        if (entries.containsKey(name)) throw new IllegalArgumentException("/hotcoco " + name + " 已被注册");
        var entry = new CommandFeature(owner, name, description, permission, Objects.requireNonNull(handler));
        if (closed || entries.putIfAbsent(name, entry) != null) throw new IllegalStateException("注册状态已变化");
        return () -> entries.remove(name, entry);
    }

    synchronized void unregister(Plugin owner) {
        entries.values().removeIf(entry -> entry.owner == owner);
    }

    synchronized void close() {
        closed = true;
        entries.clear();
    }

    void execute(CommandSender sender, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            show(sender, null, tail(args, 1));
            return;
        }
        var entry = entries.get(args[0].toLowerCase(Locale.ROOT));
        if (entry == null || !entry.visible(sender)) {
            tell(sender, DENIED);
            return;
        }
        try {
            if (args.length > 1 && args[1].equalsIgnoreCase("help")) {
                show(sender, entry, tail(args, 2));
                return;
            }
            var command = entry.normalize(sender, tail(args, 1));
            if (command == null) tell(sender, DENIED);
            else entry.handler.execute(sender, command);
        } catch (RuntimeException error) {
            entry.owner.getLogger().log(Level.WARNING, "执行 Hotcoco 指令失败", error);
            tell(sender, "指令执行失败，请联系管理员。");
        }
    }

    private List<HelpItem> visibleItems(CommandSender sender, CommandFeature scope) {
        var result = new ArrayList<HelpItem>();
        if (scope != null) scope.collect(sender, true, result);
        else for (var entry : entries.values()) {
            try {
                entry.collect(sender, false, result);
            } catch (RuntimeException error) {
                entry.owner.getLogger().log(Level.WARNING, "读取功能帮助失败", error);
            }
        }
        return result;
    }

    private void show(CommandSender sender, CommandFeature scope, List<String> args) {
        List<HelpItem> items = visibleItems(sender, scope);
        String root = scope == null ? HELP : "/hotcoco " + scope.name + " help";
        Component title = scope == null ? TITLE : scope.heading;
        var lines = HelpMenu.render(root, title, items, args);
        // 单次发送整页。不能缓存玩家的权限结果，也不需要为玩家创建翻页任务。
        Audience audience = sender;
        audience.sendMessage(Component.join(JoinConfiguration.newlines(), lines));
    }

    List<String> suggest(CommandSender sender, String[] args) {
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length <= 1) {
            var names = new ArrayList<String>();
            names.add("help");
            for (var entry : entries.values()) if (entry.visible(sender)) names.add(entry.name);
            return matching(names, prefix);
        }
        if (args[0].equalsIgnoreCase("help")) return helpSuggestions(sender, null, tail(args, 1), prefix);
        var entry = entries.get(args[0].toLowerCase(Locale.ROOT));
        if (entry == null || !entry.visible(sender)) return List.of();
        try {
            if (args.length > 2 && args[1].equalsIgnoreCase("help")) {
                return helpSuggestions(sender, entry, tail(args, 2), prefix);
            }
            return matching(entry.suggest(sender, tail(args, 1)), prefix);
        } catch (RuntimeException error) {
            entry.owner.getLogger().log(Level.WARNING, "生成 Hotcoco 指令补全失败", error);
            return List.of();
        }
    }

    private List<String> helpSuggestions(CommandSender sender, CommandFeature scope, List<String> args, String prefix) {
        if (args.size() > 2) return List.of();
        var choices = new LinkedHashSet<String>();
        var visible = visibleItems(sender, scope);
        if (args.size() == 1) {
            choices.addAll(List.of("search", "category", "page"));
            for (var item : visible) choices.add(scope == null ? item.id() : item.topic().name());
        } else if (args.getFirst().equalsIgnoreCase("category")) {
            for (var item : visible) choices.add(item.category());
        } else if (args.getFirst().equalsIgnoreCase("page")) {
            for (int n = 1; n <= Math.ceilDiv(visible.size(), 5); n++) choices.add(Integer.toString(n));
        }
        return matching(List.copyOf(choices), prefix);
    }

    private static List<String> matching(List<String> values, String prefix) {
        return values.stream().filter(Objects::nonNull).filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix))
                .distinct().toList();
    }

    private static List<String> tail(String[] args, int offset) {
        return args.length <= offset ? List.of() : List.of(Arrays.copyOfRange(args, offset, args.length));
    }

    static void tell(Audience target, String message) {
        UiText.send(target, "Hotcoco", UiTone.WARNING, message);
    }
}
