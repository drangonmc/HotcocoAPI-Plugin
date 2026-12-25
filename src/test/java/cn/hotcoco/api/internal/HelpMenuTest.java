package cn.hotcoco.api.internal;

import cn.hotcoco.api.command.HelpTopic;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class HelpMenuTest {
    private static final String ROOT = "/hotcoco demo help";
    private static final List<HelpItem> ITEMS = List.of(
            topic("menu", "打开菜单", "基础"), topic("home", "传送回家", "基础"),
            new HelpItem("demo", "领地", HelpTopic.command("sethome", "设置家")
                    .arguments("<名称> [备注]").details("保存当前位置").example("base")
                    .category("领地").cooldown("10 秒").build()),
            topic("list", "地址列表", "领地"), topic("pay", "向别人转账", "经济"),
            topic("top", "财富榜", "经济"), topic("history", "交易历史", "经济"));

    private static HelpItem topic(String action, String description, String category) {
        return new HelpItem("demo", category, HelpTopic.command(action, description).category(category).build());
    }

    private static List<Component> page(String... args) {
        return HelpMenu.render(ROOT, HelpMenu.header("可可帮助"), ITEMS, List.of(args));
    }

    private static Stream<Component> tree(Component c) {
        return Stream.concat(Stream.of(c), c.children().stream().flatMap(HelpMenuTest::tree));
    }

    private static String text(Component c) {
        return tree(c).map(piece -> ((TextComponent) piece).content()).reduce("", String::concat);
    }

    private static String command(ClickEvent<?> event) {
        return ((ClickEvent.Payload.Text) event.payload()).value();
    }

    @Test void fiveRowsAndNineLinesWithClickableNavigation() {
        var page = page();
        assertEquals(9, page.size());
        assertTrue(text(page.get(2)).contains("menu"));
        assertTrue(text(page.get(6)).contains("pay"));
        assertTrue(text(page("2").get(2)).contains("top"));
        assertTrue(text(page("category", "经济").get(2)).contains("pay"));
        assertTrue(text(page("search", "地址").get(2)).contains("list"));
        assertTrue(text(page("hme").get(2)).contains("home"));
        assertTrue(text(page("home").getFirst()).contains("详情"));
        assertTrue(page.stream().flatMap(HelpMenuTest::tree).anyMatch(c -> c.clickEvent() != null
                && command(c.clickEvent()).equals(ROOT + " page 2")));
        assertTrue(page.stream().flatMap(HelpMenuTest::tree).anyMatch(c -> c.hoverEvent() != null));
        assertTrue(page.stream().flatMap(HelpMenuTest::tree).anyMatch(c -> c.clickEvent() != null
                && c.clickEvent().action() == ClickEvent.Action.SUGGEST_COMMAND
                && command(c.clickEvent()).equals("/hotcoco demo sethome ")));
        assertTrue(page.stream().flatMap(HelpMenuTest::tree).filter(c -> c.clickEvent() != null)
                .filter(c -> c.clickEvent().action() == ClickEvent.Action.RUN_COMMAND)
                .map(c -> command(c.clickEvent()))
                .allMatch(target -> target.equals(ROOT) || target.startsWith(ROOT + " ")));
    }

    @Test void crowdedCategoriesAndLongArgumentsRemainReachable() {
        var entries = new ArrayList<HelpItem>();
        for (int i = 0; i < 15; i++) entries.add(topic("action" + i, "一段非常长的描述".repeat(8), "分类" + i));
        var page = HelpMenu.render(ROOT, HelpMenu.header("自定义帮助"), entries, List.of("3"));
        assertEquals(9, page.size());
        assertTrue(text(page.get(6)).contains("action14"));
        for (var line : page) assertTrue(ChatWidth.pixels(text(line)) <= 312, text(line));
        assertTrue(text(page("9999999999999999999999999").get(2)).length() > 0);
        assertEquals(9, HelpMenu.render(ROOT, HelpMenu.header("空"), List.of(), List.of()).size());
    }

    @Test void searchIncludesArgumentsAndDetailsAndSupportsReturningFromFilteredPage() {
        var found = page("search", "名称");
        assertTrue(text(found.get(2)).contains("sethome"));
        assertTrue(text(page("search", "当前位置").get(2)).contains("sethome"));
        var detail = page("view", "demo.sethome", "page", "1", "search", "名称");
        assertTrue(tree(detail.getLast()).anyMatch(c -> c.clickEvent() != null
                && command(c.clickEvent()).equals(ROOT + " page 1 search 名称")));
        assertFalse(text(page("nomatch").get(1)).contains("是否想查"));
    }

    @Test void allFourShortCategoriesFitAndLongLabelsDoNotWrap() {
        var topics = new ArrayList<>(ITEMS);
        topics.add(topic("audit", "审查", "管理"));
        var page = HelpMenu.render(ROOT, HelpMenu.header("可可"), topics, List.of());
        assertTrue(text(page.get(1)).contains("管理"));
        var tabs = List.of(topic("foo", "长标签", "十分漫长的标签一"),
                topic("bar", "长标签", "十分漫长的标签二"), topic("next", "长标签", "十分漫长的标签三"),
                topic("last", "长标签", "十分漫长的标签四"), topic("extra", "长标签", "十分漫长的标签五"));
        assertTrue(ChatWidth.pixels(text(HelpMenu.render(ROOT, HelpMenu.header("长标题".repeat(16)), tabs, List.of()).get(1))) <= 312);
    }

    @Test void namesAreLiteralAndCannotInjectOtherCommands() {
        assertThrows(IllegalArgumentException.class, () -> HelpTopic.command("/op me", "test").build());
        assertThrows(IllegalArgumentException.class, () -> HelpTopic.command("info", "test\n/stop").build());
        assertThrows(IllegalArgumentException.class, () -> HelpTopic.command("help", "reserved").build());
        assertThrows(IllegalArgumentException.class, () -> HelpTopic.command("ok", "test").category("x /op").build());
    }
}
