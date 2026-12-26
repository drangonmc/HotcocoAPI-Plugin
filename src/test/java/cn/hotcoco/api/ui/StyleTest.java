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

    private List<Integer> colors(Component line) {
        return line.children().stream().map(part -> part.color().value()).toList();
    }

    static String plain(Component c) {
        StringBuilder text = new StringBuilder(((TextComponent)c).content());
        for (var part : c.children()) text.append(plain(part));
        return text.toString();
    }
}
