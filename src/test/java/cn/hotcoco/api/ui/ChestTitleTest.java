package cn.hotcoco.api.ui;

import cn.hotcoco.api.text.Gradient;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.Test;

import static cn.hotcoco.api.ui.StyleTest.plain;
import static net.kyori.adventure.text.format.TextColor.color;
import static org.junit.jupiter.api.Assertions.*;

class ChestTitleTest {
    @Test void titleKeepsTheBoldNameSeparateFromTheStatusAndAllowsCustomColors() {
        var custom = ChestTitle.of("◆", "商品详情", "#1042 · 限时拍卖", color(0xDC5209), color(0x202C3E));
        assertEquals("◆ 商品详情 [#1042 · 限时拍卖]", plain(custom));
        assertEquals(0xDC5209, custom.color().value());
        assertEquals(0x202C3E, custom.children().getFirst().color().value());
        assertEquals(TextDecoration.State.TRUE, custom.children().getFirst().decoration(TextDecoration.BOLD));
        assertEquals(TextDecoration.State.FALSE, custom.decoration(TextDecoration.ITALIC));
        assertSame(custom, child(custom).title());
        assertEquals("⌂ 商铺街 [暂无店铺]", plain(ChestTitle.of("⌂","商铺街","暂无店铺")));
        assertEquals("⚠ 确认关闭商铺 [不可撤销]", plain(ChestTitle.of("⚠","确认关闭商铺","不可撤销")));
        assertEquals("✦ 玩家市场 [142 件在售]", plain(ChestTitle.of("✦","玩家市场","142 件在售")));
    }

    @Test void existingComponentsGainTheSameStructureWithoutDuplicatingBrackets() {
        assertEquals("✦ 玩家市场 [142]", plain(child(Component.text("玩家市场 · 142")).title()));
        assertEquals("⌂ 商铺街 [暂无店铺]", plain(child(Component.text("⌂ 商铺街 [暂无店铺]")).title()));
        assertEquals("✦ 小店 [浏览]", plain(child(Gradient.BRAND.text("小店 · 浏览")).title()));
        assertEquals("✦ 邮箱 [功能]", plain(child(Component.text("邮箱")).title()));
    }

    @Test void rejectsBrokenOrMultilineParts() {
        assertThrows(IllegalArgumentException.class, () -> ChestTitle.of("", "菜单", "状态"));
        assertThrows(IllegalArgumentException.class, () -> ChestTitle.of("✦", "  ", "状态"));
        assertThrows(IllegalArgumentException.class, () -> ChestTitle.of("✦", "菜单", "   "));
        assertThrows(IllegalArgumentException.class, () -> ChestTitle.of("✦", "菜单", "一\n二"));
        assertThrows(IllegalArgumentException.class, () -> ChestTitle.of("✦", "菜单", "A] [B"));
    }

    private static ChestMenu child(Component title) {
        return ChestMenu.child(title, p -> {}, p -> {}).build();
    }
}
