package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;

import java.util.Objects;
import java.util.regex.Pattern;

import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.TextColor.color;
import static net.kyori.adventure.text.format.TextDecoration.*;

/** 所有箱子共用的标题结构。符号和摘要用强调色，标题正文单独加粗。 */
public final class ChestTitle {
    public static final TextColor INK = color(0x1E293B);
    public static final TextColor BLUE = color(0x0369A1);
    public static final TextColor TEAL = color(0x0F766E);
    public static final TextColor ORANGE = color(0xC2410C);
    public static final TextColor RED = color(0xBE123C);
    private static final TextColor BRACKETS = color(0x475569);
    private static final Pattern GLYPH = Pattern.compile("\\X");
    private static final Pattern OLD_PREFIX = Pattern.compile("^(\\X)\\s+(.+)$");
    private static final Pattern CONTROLS = Pattern.compile("\\p{Cc}");

    private ChestTitle() {}

    public static Component of(String symbol, String name, String status) {
        return of(symbol, name, status, BLUE, INK);
    }

    public static Component of(String symbol, String name, String status, TextColor accent) {
        return of(symbol, name, status, accent, INK);
    }

    public static Component of(String symbol, String name, String status, TextColor accent, TextColor ink) {
        symbol = part(symbol);
        if (!GLYPH.matcher(symbol).matches()) throw new IllegalArgumentException("标题开头请使用一个符号");
        return compose(symbol, text(part(name)), part(status), Objects.requireNonNull(accent), Objects.requireNonNull(ink));
    }

    private static Component compose(String symbol, Component name, String status, TextColor accent, TextColor ink) {
        return text(symbol + " ", accent).decoration(ITALIC, false).decoration(BOLD, false)
                .append(name.color(ink).decorate(BOLD))
                .append(text(" [", BRACKETS))
                .append(text(status, accent))
                .append(text("]", BRACKETS));
    }

    static String part(String value) {
        if (value.isBlank() || value.codePoints().anyMatch(Character::isISOControl)
                || value.indexOf('[') >= 0 || value.indexOf(']') >= 0) {
            throw new IllegalArgumentException("标题各段须为非空单行，方括号由框架添加");
        }
        return value.strip();
    }

    /** 0.4 允许直接传普通文字、渐变组件或“名称 · 状态”。集中适配，避免每次翻页重新生成。 */
    static Component normalize(Component original, String fallback, boolean confirmation) {
        if (standard(original)) return original;
        String symbol = confirmation ? "⚠" : "✦";
        var accent = confirmation ? RED : BLUE;
        var plain = new StringBuilder();
        if (!readText(original, plain)) return compose(symbol, original, fallback, accent, INK);
        String value = CONTROLS.matcher(plain).replaceAll(" ").strip();
        var prefix = OLD_PREFIX.matcher(value);
        if (prefix.matches() && !Character.isLetterOrDigit(value.codePointAt(0))) {
            symbol = prefix.group(1);
            value = prefix.group(2);
        }
        int split = value.lastIndexOf(" [");
        if (split > 0 && value.endsWith("]")) {
            fallback = value.substring(split + 2, value.length() - 1);
            value = value.substring(0, split);
        } else if ((split = value.indexOf(" · ")) > 0) {
            fallback = value.substring(split + 3);
            value = value.substring(0, split);
        }
        value = clean(value, "菜单");
        return compose(symbol, text(value), clean(fallback, "详情"), accent, INK);
    }

    private static String clean(String value, String fallback) {
        return value.isBlank() ? fallback : value.strip().replace('[', '［').replace(']', '］');
    }

    private static boolean standard(Component component) {
        var parts = component.children();
        return component instanceof TextComponent prefix && prefix.content().endsWith(" ")
                && parts.size() == 4 && parts.getFirst().decoration(BOLD) == State.TRUE
                && parts.get(1) instanceof TextComponent open && open.content().equals(" [")
                && parts.get(2) instanceof TextComponent status && !status.content().isBlank()
                && parts.get(3) instanceof TextComponent end && end.content().equals("]")
                && GLYPH.matcher(prefix.content().strip()).matches();
    }

    private static boolean readText(Component source, StringBuilder target) {
        if (!(source instanceof TextComponent literal)) return false;
        target.append(literal.content());
        for (var child : literal.children()) if (!readText(child, target)) return false;
        return true;
    }
}
