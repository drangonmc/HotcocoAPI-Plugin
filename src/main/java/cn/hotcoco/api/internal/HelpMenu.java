package cn.hotcoco.api.internal;

import cn.hotcoco.api.text.Gradient;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextColor;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static cn.hotcoco.api.internal.ChatWidth.fit;
import static cn.hotcoco.api.internal.ChatWidth.pixels;
import static net.kyori.adventure.text.Component.text;

/** 只接收已按权限筛选的条目。所有可执行的按钮只打开帮助，业务指令只填入输入栏。 */
final class HelpMenu {
    private static final int PAGE = 5;
    private static final int TABS = 4;
    private static final TextColor SKY = TextColor.color(0x38BDF8);
    private static final TextColor ACTION = TextColor.color(0x7DD3FC);
    private static final TextColor VIOLET = TextColor.color(0x818CF8);
    private static final TextColor REQUIRED = TextColor.color(0xFDBA74);
    private static final TextColor MUTED = TextColor.color(0x94A3B8);
    private static final TextColor QUIET = TextColor.color(0x54677F);
    private static final TextColor WHITE = TextColor.color(0xE2E8F0);
    private static final TextColor ADMIN = TextColor.color(0xF472B6);
    private static final TextColor OK = TextColor.color(0x4ADE80);
    private static final TextColor ERROR = TextColor.color(0xF87171);
    private static final Pattern ARG = Pattern.compile("<[^>]+>|\\[[^]]+]|[^<\\[]+|.");
    private static final Component START = Gradient.of(0x203B5A, 0x38BDF8).text("────── ✦ ");
    private static final Component END = Gradient.of(0x818CF8, 0x293653).text(" ──────");
    private static final Component LEGEND = text("悬停看说明 · 点击填入    ", MUTED)
            .append(text("<必填> ", REQUIRED)).append(text("[选填]", MUTED));
    private static final Component BLANK = text(" ");
    private static final Component DASH = text("—", QUIET);

    private HelpMenu() {}

    static List<Component> render(String root, Component title, List<HelpItem> visible, List<String> args) {
        var query = HelpQuery.parse(args);
        var items = query.filter(visible);
        String notice = query.message();
        boolean suggestions = false;
        if (!query.detail().isEmpty()) {
            var hits = query.find(items);
            if (hits.size() == 1) return detail(root, hits.getFirst(), query);
            items = hits.isEmpty() ? query.alternatives(items) : hits;
            if (items.isEmpty()) notice = "指令不存在或没有权限";
            else notice = hits.isEmpty() ? "未找到，是否想查这些指令？" : "找到多个匹配项，请选择详情";
            suggestions = true;
        }
        int pages = Math.max(1, (items.size() + PAGE - 1) / PAGE);
        int page = Math.min(query.page(), pages);
        if (page != query.page() && !suggestions) notice = "已显示最后一页";
        var lines = new ArrayList<Component>(9);
        lines.add(title);
        lines.add(!notice.isEmpty() ? text(notice, ERROR).append(back(root))
                : categories(root, visible, query));
        int from = (page - 1) * PAGE;
        for (int offset = 0; offset < PAGE; offset++) {
            if (offset == 0 && items.isEmpty()) {
                lines.add(text(visible.isEmpty() ? "暂无可用指令或没有权限" : "没有匹配的指令，请换个关键词", ERROR));
            } else if (from + offset < items.size()) {
                var item = items.get(from + offset);
                String target = item.overview() && root.equals("/hotcoco help")
                        ? item.path() + " help" : root + " view " + item.id() + query.suffix(page);
                lines.add(row(item, target));
            } else lines.add(BLANK);
        }
        lines.add(footer(root, query, page, pages, items.size()));
        lines.add(LEGEND);
        return lines;
    }

    static Component header(String label) {
        return START.append(Gradient.BRAND.text(fit(label, 162))).append(END);
    }

    private static Component categories(String root, List<HelpItem> visible, HelpQuery query) {
        if (!query.search().isEmpty()) {
            return text("搜索  ", MUTED).append(text(fit(query.search(), 170), ACTION)).append(back(root));
        }
        var groups = visible.stream().map(HelpItem::category).distinct().toList();
        int count = Math.max(1, (groups.size() + TABS - 1) / TABS);
        int tab = Math.min(count, query.tabs());
        int start = (tab - 1) * TABS;
        var bar = Component.text().append(text("分类 ", MUTED));
        bar.append(button(query.category().isEmpty() ? "[• 全部]" : "[全部]",
                query.category().isEmpty() ? SKY : MUTED, root, "显示全部指令"));
        for (int i = start; i < Math.min(groups.size(), start + TABS); i++) {
            String group = groups.get(i);
            boolean active = group.equalsIgnoreCase(query.category());
            var color = active ? SKY : group.equals("管理") ? ADMIN : MUTED;
            int available = groups.size() <= 3 ? 55 : 38;
            String label = " [" + (active ? "• " : "") + fit(group, available) + "]";
            String target = root + (tab > 1 ? " tabs " + tab : "") + " category " + group;
            bar.append(button(label, color, target, "只看 " + group));
        }
        if (count > 1) {
            int next = tab == count ? 1 : tab + 1;
            bar.append(button(" [»]", SKY, root + " tabs " + next, "切换分类 " + next + "/" + count));
        }
        return bar.build();
    }

    private static Component row(HelpItem item, String target) {
        var topic = item.topic();
        String path = fit(item.path(), 176);
        String arguments = fit(topic.arguments(), Math.max(0, 197 - pixels(path)));
        int room = 231 - pixels(path) - pixels(arguments);
        String desc = fit(topic.summary(), room);
        var line = Component.text().append(text("▸ ", SKY)).append(command(path));
        if (!arguments.isEmpty()) line.append(text(" ")).append(arguments(arguments));
        if (!desc.isEmpty()) line.append(text(" − ", QUIET)).append(text(desc, WHITE));
        var main = line.build().hoverEvent(tooltip(item)).clickEvent(ClickEvent.suggestCommand(item.path() + " "));
        return text("").append(main).append(button(" [详情]", ACTION, target, "查看完整用法与示例"));
    }

    private static Component command(String path) {
        int split = path.lastIndexOf(' ') + 1;
        return text(path.substring(0, split), MUTED).append(text(path.substring(split), ACTION));
    }

    private static Component arguments(String pattern) {
        var parts = Component.text();
        var matcher = ARG.matcher(pattern);
        while (matcher.find()) {
            String token = matcher.group();
            parts.append(text(token, token.startsWith("<") ? REQUIRED : MUTED));
        }
        return parts.build();
    }

    private static Component tooltip(HelpItem item) {
        var topic = item.topic();
        var hover = Component.text().append(command(item.path())).append(text(" "))
                .append(arguments(topic.arguments())).appendNewline().append(text(topic.summary(), WHITE));
        if (!topic.details().isEmpty()) hover.appendNewline().append(text(topic.details(), WHITE));
        if (!topic.example().isEmpty()) hover.appendNewline().append(text("示例  ", MUTED)).append(text(item.example(), ACTION));
        if (!topic.aliases().isEmpty()) hover.appendNewline().append(text("别名  " + String.join("、", topic.aliases()), MUTED));
        if (!topic.cooldown().isEmpty()) hover.appendNewline().append(text("冷却  " + topic.cooldown(), MUTED));
        hover.appendNewline().append(text("权限  " + item.access() + " ✓", OK));
        return hover.appendNewline().append(text("点击填入聊天框，确认后再发送", REQUIRED)).build();
    }

    private static List<Component> detail(String root, HelpItem item, HelpQuery query) {
        var topic = item.topic();
        var lines = new ArrayList<Component>(9);
        lines.add(header("指令详情 · " + topic.category()));
        lines.add(command(fit(item.path(), 290)).hoverEvent(tooltip(item))
                .clickEvent(ClickEvent.suggestCommand(item.path() + " ")));
        lines.add(topic.arguments().isEmpty() ? text("参数  无", MUTED)
                : text("参数  ", MUTED).append(arguments(fit(topic.arguments(), 246))).hoverEvent(arguments(topic.arguments())));
        lines.add(field("用途", topic.summary(), WHITE));
        lines.add(field("说明", topic.details(), WHITE));
        lines.add(field("示例", item.example(), ACTION).clickEvent(ClickEvent.suggestCommand(item.example())));
        String aliases = topic.aliases().isEmpty() ? "无" : String.join("、", topic.aliases());
        lines.add(field("别名", aliases + "   冷却  " + (topic.cooldown().isEmpty() ? "未标注" : topic.cooldown()), MUTED));
        lines.add(field("权限", item.access() + " ✓", OK));
        lines.add(button("[« 返回列表]", SKY, root + query.suffix(query.page()), "返回原来的页面")
                .append(text("    [填入指令]", ACTION).clickEvent(ClickEvent.suggestCommand(item.path() + " "))
                        .hoverEvent(text("只填入，不会自动执行", REQUIRED))));
        return lines;
    }

    private static Component field(String label, String value, TextColor color) {
        return text(label + "  ", MUTED).append(value.isEmpty() ? DASH : text(fit(value, 250), color)
                .hoverEvent(text(value, color)));
    }

    private static Component footer(String root, HelpQuery query, int page, int pages, int size) {
        var bar = Component.text();
        bar.append(page > 1 ? button("[« 上一页]", SKY, root + query.suffix(page - 1), "上一页") : text("[« 上一页]", QUIET));
        bar.append(text("   " + page + " / " + pages + "  共 " + size + " 条   ", WHITE));
        bar.append(page < pages ? button("[下一页 »]", SKY, root + query.suffix(page + 1), "下一页") : text("[下一页 »]", QUIET));
        return bar.append(text("  [搜索]", VIOLET).hoverEvent(text("输入指令名或说明中的关键词", ACTION))
                .clickEvent(ClickEvent.suggestCommand(root + " search "))).build();
    }

    private static Component button(String label, TextColor color, String command, String hint) {
        return text(label, color).clickEvent(ClickEvent.runCommand(command)).hoverEvent(text(hint, WHITE));
    }

    private static Component back(String root) {
        return button("  [全部]", SKY, root, "清除筛选");
    }
}
