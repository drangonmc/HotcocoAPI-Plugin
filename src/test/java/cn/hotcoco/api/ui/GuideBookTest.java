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
                "点击在聊天栏查看完整出售帮助"), lore);
        assertNull(guide.binding(UiClick.RIGHT));
        assertThrows(IllegalArgumentException.class, () ->
                GuideBook.builder("说明", "指南", "用途").help("market sell", "查看帮助").build());
    }

    @Test void customGuidePersistsAcrossAllPagesAndCostsNoContentCellsOnTop() {
        for (int total : List.of(0,1,28,29,56,57)) {
            var menu = ChestMenu.child(Component.text("商铺街"), p -> {}, p -> {})
                    .guide(book()).items(total, i -> fail("不应提前生成物品")).build();
            assertEquals(28,menu.slots().size());
            assertEquals(4,menu.guideSlot());
            assertEquals(Material.BOOK,menu.fixed().get(4).material());
            assertTrue(menu.showsGuide(1));
            assertEquals(total > 28, menu.showsGuide(2));
            assertTrue(menu.showsGuide(menu.first().pages()));
            assertFalse(menu.fixed().containsKey(45));
        }
        var custom = ChestMenu.main(Component.text("门店")).guide(2,book()).build();
        assertEquals(2,custom.guideSlot());
        assertFalse(custom.fixed().containsKey(4));
    }

    @Test void guideMergesWithThePrimaryActionWithoutReplacingTheButton() {
        var clicks = new AtomicInteger();
        var sort = UiControls.sort(List.of("时间","总价"),0,true,
                p -> clicks.incrementAndGet(),p -> clicks.addAndGet(10),p -> clicks.addAndGet(100));
        var menu = ChestMenu.main(Component.text("市场"),book()).button(4,sort)
                .items(29,i -> sort).page(2).build();
        var merged = menu.fixed().get(4);
        assertEquals(Material.COMPARATOR, merged.material());
        assertTrue(merged.lore().stream().map(StyleTest::plain).anyMatch(s -> s.contains("上架时锁定")));
        merged.binding(UiClick.LEFT).action().accept(null);
        merged.binding(UiClick.RIGHT).action().accept(null);
        merged.binding(UiClick.SHIFT_LEFT).action().accept(null);
        assertEquals(111,clicks.get());
        assertTrue(menu.showsGuide(2));
    }

    @Test void noGuideIsInventedOrInferredFromAnOrdinaryBook() {
        var entry = UiButton.of(Material.BOOK, "◆", "收件箱").left("查看来信", p -> {}).build();
        var menu = ChestMenu.child(Component.text("邮箱"),p -> {},p -> {}).button(4,entry).button(45,entry).build();
        assertNull(menu.guide());
        assertFalse(menu.showsGuide(1));
        assertSame(entry,menu.fixed().get(4));
        assertSame(entry,menu.fixed().get(45));
        var confirm = new Confirmation(Component.text("确认"),UiButton.of(Material.PAPER,"◆","费用").build(),
                p -> {},p -> {},p -> true,p -> {},p -> {}).menu();
        assertFalse(confirm.showsGuide(1));
        assertEquals(5,confirm.fixed().size());
    }

    @Test void noLostContentOrNavigationCollisions() {
        assertThrows(IllegalArgumentException.class, () -> ChestMenu.main(Component.text("列表"))
                .guide(45,book()).items(29,i -> book()).build());
        var menu = ChestMenu.main(Component.text("列表")).guide(10,book()).items(28,i -> book()).build();
        assertEquals(27,menu.slots().size());
        assertEquals(2,menu.first().pages());
    }
}
