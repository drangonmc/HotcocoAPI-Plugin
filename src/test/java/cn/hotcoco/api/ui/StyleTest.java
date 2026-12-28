package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.Test;

import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class StyleTest {
    @Test void dualActionsUseTheExactTwoStrips() {
        var left = UiText.action(UiClick.LEFT, "组件功能");
        var right = UiText.action(UiClick.RIGHT, "组件功能");
        assertEquals("▍ 左键 ▸ 组件功能", plain(left));
        assertEquals("▍ 右键 ▸ 组件功能", plain(right));
        assertEquals(List.of(0x34D399,0xA7F3D0,0x475569,0xCBD5E1), colors(left));
        assertEquals(List.of(0x38BDF8,0xBAE6FD,0x475569,0xCBD5E1), colors(right));
        assertEquals(TextDecoration.State.FALSE, left.decoration(TextDecoration.ITALIC));
    }

    @Test void valuesAreLiteralAndDisabledHintsCarryNoClicks() {
        var message = UiText.message("邮箱", UiTone.SUCCESS, "<red>已送达</red>");
        assertTrue(plain(message).contains("<red>已送达</red>"));
        assertEquals("⌂ 公会驻地", plain(UiText.title("⌂","公会驻地", UiTone.SUCCESS)));
        assertNull(UiText.locked("已是首页").clickEvent());
        assertThrows(IllegalArgumentException.class, () -> UiText.title("", "驻地", UiTone.INFO));
    }

    @Test void simpleClickHintsAreCompactButSpecialActionsKeepTheirGesture() {
        var single = UiButton.of(org.bukkit.Material.BOOK, "✦", "刷新").left("刷新", p -> {}).build();
        assertEquals("点击刷新", plain(single.lore().getLast()));
        var existing = UiButton.of(org.bukkit.Material.BOOK, "✦", "进入").left("点击进入市场", p -> {}).build();
        assertEquals("点击进入市场", plain(existing.lore().getLast()));
        var same = UiButton.of(org.bukkit.Material.BOOK, "✦", "一页")
                .left("前往第 2 页", p -> {}).right("前往第 2 页", p -> {}).build();
        assertEquals(1, same.lore().size());
        assertEquals("点击前往第 2 页", plain(same.lore().getFirst()));
        assertNotNull(same.binding(UiClick.RIGHT));
        var dual = UiButton.of(org.bukkit.Material.BOOK, "✦", "不同")
                .left("选购", p -> {}).right("查看详情", p -> {}).build();
        assertEquals(List.of("▍ 左键 ▸ 选购","▍ 右键 ▸ 查看详情"),
                dual.lore().stream().map(StyleTest::plain).toList());
        var danger = UiControls.danger(org.bukkit.Material.TNT, "解散", "不可撤销", "", p -> {});
        assertTrue(plain(danger.lore().getLast()).contains("Shift+右键"));
        assertNull(danger.binding(UiClick.LEFT));
        var search = UiControls.search("查找", "", 9, p -> {}, p -> {});
        assertEquals("点击输入搜索关键词", plain(search.lore().getLast()));
        assertFalse(search.lore().stream().map(StyleTest::plain).anyMatch(t -> t.contains("右键")));
    }

    private List<Integer> colors(Component line) {
        return line.children().stream().map(part -> part.color().value()).toList();
    }

    static String plain(Component c) {
        StringBuilder text = new StringBuilder(((TextComponent)c).content());
        for (var part : c.children()) text.append(plain(part));
        return text.toString();
    }
}
