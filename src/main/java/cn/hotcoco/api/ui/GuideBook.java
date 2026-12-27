package cn.hotcoco.api.ui;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.TextDecoration.BOLD;

/** 普通书说明卡。展示的业务指令只作提示，左键只发送说明或打开统一帮助。 */
public final class GuideBook {
    private static final Pattern FEATURE = Pattern.compile("[a-zA-Z][a-zA-Z0-9_-]{0,31}");
    private final String title;
    private final String tag;
    private final String summary;
    private final List<Component> rows = new ArrayList<>();
    private final List<Component> warnings = new ArrayList<>();
    private String command;
    private String feature;
    private String hint = "在聊天栏查看完整说明";
    private String rightHint;
    private Consumer<Player> right;

    private GuideBook(String title, String tag, String summary) {
        this.title = line(title);
        this.tag = ChestTitle.part(tag);
        this.summary = line(summary);
    }

    public static GuideBook builder(String title, String tag, String summary) {
        return new GuideBook(title, tag, summary);
    }

    public GuideBook field(String label, String value) {
        return field(label, text(line(value), UiText.VALUE));
    }

    public GuideBook field(String label, Component value) {
        rows.add(UiText.field(line(label), value));
        return this;
    }

    public GuideBook field(String label, Component value, String note) {
        rows.add(UiText.field(line(label), value).append(text("  ·  " + line(note), UiText.LABEL)));
        return this;
    }

    public GuideBook warning(String warning) {
        warnings.add(text("⚠ " + line(warning), UiTone.WARNING.color).decorate(BOLD));
        return this;
    }

    /** 只显示，不会把寄售、扣费等操作绑定到说明书。 */
    public GuideBook command(String command) {
        this.command = line(command);
        if (!this.command.startsWith("/")) throw new IllegalArgumentException("对应指令应以 / 开头");
        return this;
    }

    /** 左键查看已注册的 /hotcoco <功能名> help。未指定时将本书内容发到聊天栏。 */
    public GuideBook help(String feature, String hint) {
        if (!FEATURE.matcher(feature).matches() || feature.equalsIgnoreCase("help")) {
            throw new IllegalArgumentException("请填写已注册的一级功能名");
        }
        this.feature = feature;
        this.hint = line(hint);
        return this;
    }

    /** 允许保留刷新等辅助操作。 */
    public GuideBook right(String hint, Consumer<Player> action) {
        rightHint = line(hint);
        right = Objects.requireNonNull(action);
        return this;
    }

    public UiButton build() {
        var builder = UiButton.of(Material.BOOK, "✦", title).badge("[" + tag + "]").description(summary);
        if (!rows.isEmpty() || !warnings.isEmpty() || command != null) builder.line(Component.empty());
        rows.forEach(builder::line);
        warnings.forEach(builder::line);
        if (command != null) builder.field("对应指令", text(command, UiText.NOTE));
        if (right != null) builder.right(rightHint, right);
        return builder.asBook(hint, feature);
    }

    static Consumer<Player> show(Component title, List<Component> body, String feature) {
        return player -> {
            player.closeInventory();
            if (feature != null && player.performCommand("hotcoco " + feature + " help")) return;
            Audience audience = player;
            audience.sendMessage(Component.text().append(title).appendNewline()
                    .append(Component.join(JoinConfiguration.newlines(), body)).build());
        };
    }

    /** 通用说明不捕获玩家或插件，按界面类型复用，不缓存个性化文案。 */
    private static final class Defaults {
        static final UiButton MAIN = createStandard(true, false);
        static final UiButton MAIN_LIST = createStandard(true, true);
        static final UiButton CHILD = createStandard(false, false);
        static final UiButton CHILD_LIST = createStandard(false, true);
    }

    static UiButton standard(boolean main, boolean pages) {
        if (main) return pages ? Defaults.MAIN_LIST : Defaults.MAIN;
        return pages ? Defaults.CHILD_LIST : Defaults.CHILD;
    }

    private static UiButton createStandard(boolean main, boolean pages) {
        var book = builder("界面说明", "操作技巧", "悬停查看各项用途，按下方提示操作");
        if (pages) {
            book.field("翻页", text("点击底部箭头头颅", UiTone.INFO.color))
                    .field("快速翻页", text("Shift+左键", UiTone.INFO.color), "直达首页或末页");
        }
        if (main) book.field("返回", "海洋之心打开服务器主菜单").command("/cd");
        else book.field("上一级", "左上角箭矢").field("插件主页", "底部下界之星");
        return book.build();
    }

    private static String line(String text) {
        if (text.isBlank() || text.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("请填写非空单行说明");
        }
        return text.strip();
    }
}
