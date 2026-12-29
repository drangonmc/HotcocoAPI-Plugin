package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.TextColor.color;
import static net.kyori.adventure.text.format.TextDecoration.*;

/** 统一展示格式。字符串按原文显示，玩家输入中的标签不会改动颜色或生成点击事件。 */
public final class UiText {
    public static final TextColor BODY = color(0xCBD5E1);
    public static final TextColor NOTE = color(0xA1A1AA);
    public static final TextColor LABEL = color(0x71717A);
    public static final TextColor VALUE = color(0xF4F4F5);

    private UiText() {}

    public static Component title(String symbol, String label, UiTone tone) {
        if (symbol.isBlank() || label.isBlank()) throw new IllegalArgumentException("功能名称需要图标和文字");
        symbol = symbol.strip();
        String prefix = symbol + " ";
        if (UiValue.identifier(symbol)) {
            return text(prefix, LABEL).decorate(BOLD).decoration(ITALIC, false)
                    .append(text(label, tone.titleColor()));
        }
        return text(prefix + label, tone.titleColor()).decorate(BOLD).decoration(ITALIC, false);
    }

    public static Component note(String value) {
        return text(value, NOTE).decoration(ITALIC, false);
    }

    public static Component field(String label, String value) {
        return field(label, UiValue.forField(label, value).text(value));
    }

    public static Component field(String label, Component value) {
        return text(label + "  ", LABEL).decoration(ITALIC, false).append(value);
    }

    /** 单一普通操作省略键名，不重复添加“点击”。特殊按键仍要明确告知玩家。 */
    public static Component click(String description) {
        if (description.isBlank()) throw new IllegalArgumentException("请说明点击后会发生什么");
        String hint = description.strip();
        if (hint.startsWith("点击")) hint = hint.substring(2).stripLeading();
        return text("点击", color(0xA7F3D0)).decoration(ITALIC, false).append(text(hint, BODY));
    }

    public static Component action(UiClick click, String description) {
        if (description.isBlank()) throw new IllegalArgumentException("请说明点击后会发生什么");
        return Component.text().decoration(ITALIC, false)
                .append(text("▍ ", color(click.strip)))
                .append(text(click.label + " ", color(click.ink)))
                .append(text("▸ ", color(0x475569)))
                .append(text(description, BODY)).build();
    }

    public static Component locked(String reason) {
        return text("▍ 暂不可用 ▸ " + reason, LABEL).decoration(ITALIC, false);
    }

    public static Component message(String feature, UiTone tone, String content) {
        return message(feature, tone, text(content, BODY));
    }

    public static Component message(String feature, UiTone tone, Component content) {
        return message(UiBrand.API, feature, tone, content);
    }

    public static Component message(UiBrand brand, String feature, UiTone tone, String content) {
        return message(brand, feature, tone, text(content, BODY));
    }

    public static Component message(UiBrand brand, String feature, UiTone tone, Component content) {
        return Component.text().append(brand.prefix(feature))
                .append(text(" " + tone.symbol + " ", tone.color)).append(content).build();
    }

    public static void send(net.kyori.adventure.audience.Audience viewer, String feature,
                            UiTone tone, String content) {
        viewer.sendMessage(message(feature, tone, content));
    }

    public static void send(net.kyori.adventure.audience.Audience viewer, UiBrand brand, String feature,
                            UiTone tone, String content) {
        viewer.sendMessage(message(brand, feature, tone, content));
    }

    public static Component normal(Component line) {
        return line.decoration(TextDecoration.ITALIC, false);
    }
}
