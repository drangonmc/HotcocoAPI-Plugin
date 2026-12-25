package cn.hotcoco.api.internal;

import java.util.regex.Pattern;

/** 为默认聊天宽度留出边距。资源包可能改变字宽，省略的文字可在悬停时查看。 */
final class ChatWidth {
    private static final Pattern CHARACTER = Pattern.compile("\\X");

    private ChatWidth() {}

    static int pixels(String value) {
        int width = 0;
        for (int i = 0; i < value.length();) {
            int code = value.codePointAt(i);
            width += advance(code);
            i += Character.charCount(code);
        }
        return width;
    }

    private static int advance(int code) {
        return switch (code) {
            case ' ' -> 4;
            case 'i', '!', ':', '.', ',', '\'', '|' -> 2;
            case 'l' -> 3;
            case 'I', '[', ']', '(', ')', 't' -> 5;
            case '@', '~' -> 7;
            default -> code < 128 ? 6 : code > 65535 ? 12 : 9;
        };
    }

    static String fit(String value, int width) {
        if (width < 9) return "";
        if (pixels(value) <= width) return value;
        var cursor = CHARACTER.matcher(value);
        int used = 9;
        while (cursor.find()) {
            for (int i = cursor.start(); i < cursor.end();) {
                int code = value.codePointAt(i);
                used += advance(code);
                if (used > width) return value.substring(0, cursor.start()) + "…";
                i += Character.charCount(code);
            }
        }
        return value;
    }
}
