package cn.hotcoco.api.internal;

import cn.hotcoco.api.command.HotcocoCommand;
import cn.hotcoco.api.command.HotcocoCommands;
import cn.hotcoco.api.command.Registration;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.logging.Level;

/** 只管理第一级功能名。各插件独立决定后续参数和更细的权限。 */
final class CommandRegistry implements HotcocoCommands {
    private final ConcurrentSkipListMap<String, Entry> entries = new ConcurrentSkipListMap<>();
    private boolean closed;

    private record Entry(Plugin owner, String description, String permission, HotcocoCommand handler) {
        boolean visible(CommandSender sender) {
            return owner.isEnabled() && (permission.isEmpty() || sender.hasPermission(permission));
        }
    }

    @Override public synchronized Registration register(Plugin owner, String feature, String description,
                                                        String permission, HotcocoCommand handler) {
        if (closed || !owner.isEnabled()) throw new IllegalStateException("插件未启用，无法注册指令");
        String name = feature.toLowerCase(Locale.ROOT);
        if (!name.matches("[a-z][a-z0-9_-]{0,31}") || name.equals("help")) {
            throw new IllegalArgumentException("无效或保留的功能名 " + feature);
        }
        if (description.isBlank() || !permission.equals(permission.strip())) {
            throw new IllegalArgumentException("请填写指令描述并检查权限节点");
        }
        var entry = new Entry(owner, description, permission, Objects.requireNonNull(handler));
        if (entries.putIfAbsent(name, entry) != null) {
            throw new IllegalArgumentException("/hotcoco " + name + " 已被注册");
        }
        return () -> entries.computeIfPresent(name, (key, current) -> current == entry ? null : current);
    }

    synchronized void unregister(Plugin owner) {
        entries.values().removeIf(entry -> entry.owner() == owner);
    }

    synchronized void close() {
        closed = true;
        entries.clear();
    }

    void execute(CommandSender sender, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            tell(sender, "Hotcoco · 可用指令");
            var names = visible(sender);
            if (names.isEmpty()) tell(sender, "你当前没有可用的功能。");
            for (String name : names) {
                var entry = entries.get(name);
                if (entry != null && entry.visible(sender)) {
                    tell(sender, "/hotcoco " + name + "  " + entry.description());
                }
            }
            return;
        }
        var entry = entries.get(args[0].toLowerCase(Locale.ROOT));
        if (entry == null || !entry.visible(sender)) {
            tell(sender, "功能不存在或没有权限，输入 /hotcoco 查看可用指令。");
            return;
        }
        try {
            entry.handler().execute(sender, tail(args));
        } catch (RuntimeException error) {
            entry.owner().getLogger().log(Level.WARNING, "执行 Hotcoco 指令失败", error);
            tell(sender, "指令执行失败，请联系管理员。");
        }
    }

    List<String> suggest(CommandSender sender, String[] args) {
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length <= 1) return visible(sender).stream().filter(s -> s.startsWith(prefix)).toList();
        var entry = entries.get(args[0].toLowerCase(Locale.ROOT));
        if (entry == null || !entry.visible(sender)) return List.of();
        try {
            return entry.handler().suggest(sender, tail(args)).stream()
                    .filter(Objects::nonNull).filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .distinct().toList();
        } catch (RuntimeException error) {
            entry.owner().getLogger().log(Level.WARNING, "生成 Hotcoco 指令补全失败", error);
            return List.of();
        }
    }

    private List<String> visible(CommandSender sender) {
        return entries.entrySet().stream().filter(e -> e.getValue().visible(sender))
                .map(java.util.Map.Entry::getKey).toList();
    }

    private static List<String> tail(String[] args) {
        return List.of(Arrays.copyOfRange(args, 1, args.length));
    }

    static void tell(Audience target, String message) {
        target.sendMessage(Component.text(message));
    }
}
