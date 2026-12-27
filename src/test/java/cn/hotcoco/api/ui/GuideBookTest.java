package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static cn.hotcoco.api.ui.StyleTest.plain;
import static org.junit.jupiter.api.Assertions.*;

class GuideBookTest {
    private static UiButton book() {
        return GuideBook.builder("上架说明", "功能贴士", "将手上的物品出售到市场")
                .field("当前税率", Component.text("5%"), "上架时锁定")
                .field("在售上限", "20 份")
                .warning("已有出价的拍卖不可撤回")
                .command("/hotcoco market sell")
                .help("market", "在聊天栏查看完整出售帮助").build();
    }

    @Test void bookContainsTheProvidedContextAndNeverExecutesTheDisplayedCommand() {
        var guide = book();
        assertEquals(Material.BOOK, guide.material());
        assertEquals("✦ 上架说明 [功能贴士]", plain(guide.name()));
        var lore = guide.lore().stream().map(StyleTest::plain).toList();
        assertEquals(List.of("将手上的物品出售到市场", "", "当前税率  5%  ·  上架时锁定",
                "在售上限  20 份", "⚠ 已有出价的拍卖不可撤回", "对应指令  /hotcoco market sell", "",
                "▍ 左键 ▸ 在聊天栏查看完整出售帮助"), lore);
        assertNull(guide.binding(UiClick.RIGHT));
        assertThrows(IllegalArgumentException.class, () ->
                GuideBook.builder("说明", "指南", "用途").help("market sell", "查看帮助").build());
    }

    @Test void guideIsPageOneOnlyAndDoesNotReduceTheActualCapacity() {
        for (int total : List.of(0,1,28,29,56,57)) {
            var menu = ChestMenu.child(Component.text("商铺街"), p -> {}, p -> {})
                    .guide(book()).items(total, i -> fail("未显示的页面不应生成物品")).build();
            assertEquals(28,menu.slots().size());
            assertFalse(menu.fixed().containsKey(4));
            assertEquals(45,menu.layout().guide());
            assertTrue(menu.showsGuide(1));
            assertFalse(menu.showsGuide(2));
            assertEquals(total > 28, menu.first().multiple());
        }
        var compact = ChestMenu.main(Component.text("主界面"), book()).rows(4).build();
        assertEquals(27,compact.layout().guide());
        assertTrue(compact.showsGuide(1));
    }

    @Test void oldMainGuidesKeepTheirActionsWithoutOccupyingTheTop() {
        var clicks = new AtomicInteger();
        var old = UiButton.of(Material.EMERALD, "◆", "市场指南").description("左键选购")
                .left("查看费用", p -> clicks.addAndGet(1)).right("刷新",p -> clicks.addAndGet(10)).build();
        var menu = ChestMenu.main(Component.text("市场"),old).items(29,i -> old).page(2).build();
        assertFalse(menu.fixed().containsKey(4));
        assertEquals(Material.BOOK,menu.guide().material());
        assertFalse(menu.showsGuide(menu.first().number()));
        menu.guide().binding(UiClick.LEFT).action().accept(null);
        menu.guide().binding(UiClick.RIGHT).action().accept(null);
        assertEquals(11,clicks.get());
    }

    @Test void interactiveBookAtTopAndManualBookInCornerJoinThePageLifecycle() {
        var guide = UiButton.of(Material.BOOK, "✦", "旧版说明").left("打开旧帮助", p -> {}).build();
        var child = ChestMenu.child(Component.text("规则"), p -> {}, p -> {}).button(4, guide).build();
        assertFalse(child.fixed().containsKey(4));
        assertEquals("打开旧帮助", child.guide().binding(UiClick.LEFT).hint());
        var direct = ChestMenu.child(Component.text("列表"), p -> {}, p -> {}).button(45, book())
                .items(29, i -> guide).page(2).build();
        assertFalse(direct.fixed().containsKey(45));
        assertFalse(direct.showsGuide(direct.first().number()));
        assertTrue(direct.showsGuide(1));
    }

    @Test void oldTopBookMovesButSearchStaysAndConfirmationHasNoBook() {
        var old = UiButton.of(Material.BOOK, "◆", "规则说明").description("核对规则").build();
        var child = ChestMenu.child(Component.text("经营规则"),p -> {},p -> {}).button(4,old).build();
        assertFalse(child.fixed().containsKey(4));
        assertTrue(plain(child.guide().name()).contains("规则说明"));
        var search = UiControls.search("搜索玩家","",30,p -> {},p -> {});
        var picker = ChestMenu.child(Component.text("选择玩家"),p -> {},p -> {}).button(4,search).build();
        assertSame(search,picker.fixed().get(4));
        assertTrue(picker.showsGuide(1));
        var confirm = new Confirmation(Component.text("确认"),old,p -> {},p -> {},p -> true,p -> {},p -> {}).menu();
        assertFalse(confirm.showsGuide(1));
        assertEquals("⚠ 确认 [请核对]",plain(confirm.title()));
        assertEquals(5,confirm.fixed().size());
    }
}
