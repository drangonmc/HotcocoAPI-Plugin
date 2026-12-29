package cn.hotcoco.api.ui;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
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
    private UiBrand brand;
    private String command;
    private String feature;
    private String hint = "查看完整说明（聊天栏）";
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

    /** 只为开头的符号上品牌色，说明标题保持象牙白。 */
    public GuideBook brand(UiBrand value) {
        brand = Objects.requireNonNull(value);
        return this;
    }

    public GuideBook field(String label, String value) {
        rows.add(UiText.field(line(label), line(value)));
        return this;
    }

    public GuideBook field(String label, UiValue type, String value) {
        return field(label, type.text(line(value)));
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
        var builder = UiButton.guide(title, brand).badge("[" + tag + "]").description(summary);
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

    private static String line(String text) {
        if (text.isBlank() || text.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("请填写非空单行说明");
        }
        return text.strip();
    }
}
