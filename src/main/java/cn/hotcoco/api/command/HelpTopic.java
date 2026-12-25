package cn.hotcoco.api.command;

import org.bukkit.command.CommandSender;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** 一条帮助对应一个子指令。元数据在注册时构造，权限和可见条件在每次请求时重新判断。 */
public final class HelpTopic {
    private static final Pattern NAME = Pattern.compile("[a-zA-Z][a-zA-Z0-9_-]{0,31}");
    private static final Pattern CATEGORY = Pattern.compile("[\\p{L}\\p{N}_.-]{1,32}");
    private final String name;
    private final String summary;
    private final String category;
    private final String arguments;
    private final String details;
    private final String example;
    private final String cooldown;
    private final String permission;
    private final List<String> aliases;
    private final Predicate<CommandSender> condition;

    private HelpTopic(Builder b) {
        name = key(b.name);
        summary = line(b.summary, 96);
        if (summary.isBlank()) throw new IllegalArgumentException("请填写简短说明");
        category = b.category;
        if (!CATEGORY.matcher(category).matches() || category.equals("全部")) {
            throw new IllegalArgumentException("分类应为 1 至 32 个字母、数字、汉字或 ._-，不能使用“全部”");
        }
        arguments = line(b.arguments, 128);
        details = line(b.details, 240);
        example = line(b.example, 128);
        cooldown = line(b.cooldown, 32);
        permission = line(b.permission, 128);
        aliases = b.aliases.stream().map(HelpTopic::key).toList();
        condition = Objects.requireNonNull(b.condition);
    }

    private static String key(String input) {
        if (!NAME.matcher(input).matches() || input.equalsIgnoreCase("help")) {
            throw new IllegalArgumentException("子指令名无效或与 help 冲突");
        }
        return input.toLowerCase(Locale.ROOT);
    }

    private static String line(String value, int max) {
        if (value.length() > max || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("帮助文本必须为单行，最多 " + max + " 个字符");
        }
        return value.strip();
    }

    public static Builder command(String name, String summary) { return new Builder(name, summary); }
    public String name() { return name; }
    public String summary() { return summary; }
    public String category() { return category; }
    public String arguments() { return arguments; }
    public String details() { return details; }
    public String example() { return example; }
    public String cooldown() { return cooldown; }
    public String permission() { return permission; }
    public List<String> aliases() { return aliases; }

    /** 注册的权限和附加条件同时适用于帮助、补全和此子指令的执行。 */
    public boolean visibleTo(CommandSender sender) {
        return (permission.isEmpty() || sender.hasPermission(permission)) && condition.test(sender);
    }

    public static final class Builder {
        private final String name;
        private final String summary;
        private String category = "基础";
        private String arguments = "";
        private String details = "";
        private String example = "";
        private String cooldown = "";
        private String permission = "";
        private List<String> aliases = List.of();
        private Predicate<CommandSender> condition = sender -> true;

        private Builder(String name, String summary) {
            this.name = name;
            this.summary = summary;
        }

        public Builder category(String value) { category = value; return this; }
        /** 使用尖括号标必填，方括号标选填。 */
        public Builder arguments(String value) { arguments = value; return this; }
        public Builder details(String value) { details = value; return this; }
        /** 仅填写指令之后的示例参数。 */
        public Builder example(String value) { example = value; return this; }
        /** 仅展示，实际冷却时间由业务插件处理。 */
        public Builder cooldown(String value) { cooldown = value; return this; }
        public Builder permission(String value) { permission = value; return this; }
        public Builder aliases(String... values) { aliases = List.of(values); return this; }
        /** 只做本地、无阻塞的身份判断，不能记录或缓存发送者。 */
        public Builder when(Predicate<CommandSender> value) { condition = value; return this; }
        public HelpTopic build() { return new HelpTopic(this); }
    }
}
