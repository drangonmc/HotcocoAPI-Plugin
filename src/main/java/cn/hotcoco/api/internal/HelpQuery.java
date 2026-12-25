package cn.hotcoco.api.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** 页码、筛选和返回位置都编码在帮助指令中，不为每位玩家保存会话。 */
record HelpQuery(int page, String category, String search, String detail, int tabs, String message) {
    private static final Pattern SAFE = Pattern.compile("[\\p{L}\\p{M}\\p{N}_ .-]{1,48}");

    static HelpQuery parse(List<String> args) {
        int page = 1;
        int tabs = 1;
        String detail = "";
        String category = "";
        String search = "";
        int i = 0;
        if (args.isEmpty()) return new HelpQuery(1, "", "", "", 1, "");
        if (is(args, i, "view") && i + 1 < args.size()) {
            detail = args.get(++i);
            i++;
        }
        if (is(args, i, "tabs") && i + 1 < args.size()) {
            tabs = number(args.get(++i));
            i++;
        }
        if (is(args, i, "page") && i + 1 < args.size()) {
            page = number(args.get(++i));
            i++;
        }
        if (i < args.size()) {
            String first = args.get(i++);
            if (first.equalsIgnoreCase("category") && i + 1 == args.size()) {
                category = args.get(i);
            } else if (first.equalsIgnoreCase("search")) {
                if (i == args.size()) return error("请输入要搜索的指令或说明");
                search = String.join(" ", args.subList(i, args.size())).strip();
            } else if (i == args.size() && first.chars().allMatch(Character::isDigit)) {
                page = number(first);
            } else if (i == args.size() && detail.isEmpty()) {
                detail = first;
            } else return error("帮助参数无效，请返回列表");
        }
        if (page <= 0 || tabs <= 0) return error("页码无效，请输入正整数");
        for (String value : List.of(category, search, detail)) {
            if (!value.isEmpty() && !SAFE.matcher(value).matches()) return error("关键词无效或过长");
        }
        return new HelpQuery(page, category, search, detail, tabs, "");
    }

    private static int number(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException tooLarge) {
            return 0;
        }
    }

    private static boolean is(List<String> args, int index, String literal) {
        return index < args.size() && literal.equalsIgnoreCase(args.get(index));
    }

    private static HelpQuery error(String message) {
        return new HelpQuery(1, "", "", "", 1, message);
    }

    String suffix(int requested) {
        String filter = !category.isEmpty() ? " category " + category : !search.isEmpty() ? " search " + search : "";
        return (tabs == 1 ? "" : " tabs " + tabs) + " page " + requested + filter;
    }

    List<HelpItem> filter(List<HelpItem> items) {
        if (!category.isEmpty()) return items.stream().filter(i -> i.category().equalsIgnoreCase(category)).toList();
        if (search.isEmpty()) return items;
        String key = search.toLowerCase(Locale.ROOT);
        return items.stream().filter(i -> i.id().contains(key) || i.category().toLowerCase(Locale.ROOT).contains(key)
                || i.topic().summary().toLowerCase(Locale.ROOT).contains(key)
                || i.topic().arguments().toLowerCase(Locale.ROOT).contains(key)
                || i.topic().details().toLowerCase(Locale.ROOT).contains(key)
                || i.topic().aliases().stream().anyMatch(alias -> alias.contains(key))).toList();
    }

    /** 键入一个名称时优先精确匹配。重名时列出每个可见结果，拼错时只提建议。 */
    List<HelpItem> find(List<HelpItem> items) {
        String key = detail.toLowerCase(Locale.ROOT);
        return items.stream().filter(item -> item.id().equals(key) || item.topic().name().equals(key)
                || item.topic().aliases().contains(key)).toList();
    }

    List<HelpItem> alternatives(List<HelpItem> items) {
        String key = detail.toLowerCase(Locale.ROOT);
        var result = new ArrayList<HelpItem>(5);
        for (var item : items) {
            String name = item.topic().name();
            if (name.startsWith(key) || similar(key, name)) result.add(item);
            if (result.size() == 5) break;
        }
        return result;
    }

    // 单个字符增删、替换或相邻字母交换。只在未命中时运行，不分配距离矩阵。
    private static boolean similar(String left, String right) {
        if (left.length() > right.length()) return similar(right, left);
        int size = left.length();
        if (size < 2 || right.length() - size > 1) return false;
        int i = 0;
        while (i < size && left.charAt(i) == right.charAt(i)) i++;
        if (i == size) return true;
        if (size != right.length()) return left.regionMatches(i, right, i + 1, size - i);
        if (left.regionMatches(i + 1, right, i + 1, size - i - 1)) return true;
        return i + 1 < size && left.charAt(i) == right.charAt(i + 1) && left.charAt(i + 1) == right.charAt(i)
                && left.regionMatches(i + 2, right, i + 2, size - i - 2);
    }
}
