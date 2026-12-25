package cn.hotcoco.api.internal;

import cn.hotcoco.api.command.HelpTopic;
import cn.hotcoco.api.command.HotcocoCommand;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** 一次注册只建一份指令索引。每次访问都用当前发送者重新检查权限。 */
final class CommandFeature {
    private static final Pattern NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_-]{0,31}");
    final Plugin owner;
    final String name;
    final HotcocoCommand handler;
    final Component heading;
    private final String permission;
    private final List<HelpItem> global;
    private final List<HelpItem> local;
    private final Map<String, HelpTopic> actions;

    CommandFeature(Plugin owner, String name, String description, String permission, HotcocoCommand handler) {
        this.owner = owner;
        this.name = name;
        this.permission = permission;
        this.handler = handler;
        String title = handler.helpTitle().strip();
        if (title.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("标题必须为单行");
        heading = HelpMenu.header((title.isEmpty() ? owner.getName() : title) + " · 帮助中心");
        var all = new ArrayList<HelpItem>();
        var own = new ArrayList<HelpItem>();
        var index = new HashMap<String, HelpTopic>();
        for (var topic : handler.help()) {
            add(index, topic.name(), topic);
            for (String alias : topic.aliases()) add(index, alias, topic);
            all.add(new HelpItem(name, name, topic, permission, false));
            own.add(new HelpItem(name, topic.category(), topic, permission, false));
        }
        if (all.isEmpty()) {
            // 0.2 的插件没有元数据。总目录只显示原注册说明，不在这里调用所有插件的补全。
            var summary = ChatWidth.fit(description.replaceAll("\\p{Cc}", " ").strip(), 260);
            var fallback = HelpTopic.command(name, summary.isBlank() ? name : summary).build();
            all.add(new HelpItem(name, name, fallback, permission, true));
        }
        global = List.copyOf(all);
        local = List.copyOf(own);
        actions = Map.copyOf(index);
    }

    private static void add(Map<String, HelpTopic> map, String key, HelpTopic topic) {
        if (map.putIfAbsent(key, topic) != null) throw new IllegalArgumentException("重复的子指令或别名 " + key);
    }

    boolean visible(CommandSender sender) {
        return owner.isEnabled() && (permission.isEmpty() || sender.hasPermission(permission));
    }

    void collect(CommandSender sender, boolean scoped, List<HelpItem> result) {
        if (!visible(sender)) return;
        if (scoped && local.isEmpty()) {
            legacyHelp(sender, result);
            return;
        }
        for (var item : scoped ? local : global) {
            if (item.topic().visibleTo(sender)) result.add(item);
        }
    }

    private void legacyHelp(CommandSender sender, List<HelpItem> result) {
        var suggestions = new LinkedHashSet<String>();
        for (String value : handler.suggest(sender, List.of(""))) {
            if (value != null && NAME.matcher(value).matches() && !value.equalsIgnoreCase("help")) {
                suggestions.add(value.toLowerCase(Locale.ROOT));
            }
        }
        for (String action : suggestions) {
            var topic = HelpTopic.command(action, global.getFirst().topic().summary()).build();
            result.add(new HelpItem(name, "基础", topic, permission, false));
        }
        if (suggestions.isEmpty()) result.add(global.getFirst());
    }


    /** 业务插件仍负责最终业务权限。元数据声明的限制在进入它之前就生效。 */
    List<String> normalize(CommandSender sender, List<String> args) {
        if (args.isEmpty()) return args;
        var action = actions.get(args.getFirst().toLowerCase(Locale.ROOT));
        if (action == null) return args;
        if (!action.visibleTo(sender)) return null;
        if (args.getFirst().equals(action.name())) return args;
        var copy = new ArrayList<>(args);
        copy.set(0, action.name());
        return List.copyOf(copy);
    }

    List<String> suggest(CommandSender sender, List<String> arguments) {
        var args = normalize(sender, arguments);
        if (args == null) return List.of();
        var source = handler.suggest(sender, args);
        if (args.size() != 1) return source;
        var result = new LinkedHashSet<String>();
        result.add("help");
        for (String value : source) {
            if (value == null) continue;
            var topic = actions.get(value.toLowerCase(Locale.ROOT));
            if (topic == null || topic.visibleTo(sender)) result.add(value);
        }
        for (var entry : local) {
            var topic = entry.topic();
            if (topic.visibleTo(sender)) {
                result.add(topic.name());
                result.addAll(topic.aliases());
            }
        }
        return List.copyOf(result);
    }
}
