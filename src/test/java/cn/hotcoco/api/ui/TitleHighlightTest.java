package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.hotcoco.api.ui.StyleTest.plain;

class TitleHighlightTest {
    @Test void onlyHighlightedSegmentsAreGoldAndSurviveNormalization() {
        var amount = Component.text("250.00 金币",ChestTitle.GOLD);
        var title = ChestTitle.of("¤", Component.text("钱包 ").append(amount),
                Component.text("可用 ").append(amount));
        var normalized = ChestMenu.main(title).build().title();
        assertSame(title,normalized);
        assertEquals("¤ 钱包 250.00 金币 [可用 250.00 金币]",plain(title));
        assertEquals(TextDecoration.State.TRUE, title.children().getFirst().decoration(TextDecoration.BOLD));
        assertEquals(ChestTitle.INK,title.children().getFirst().color());
        assertEquals(ChestTitle.GOLD,title.children().getFirst().children().getFirst().color());
        assertEquals(ChestTitle.GOLD,title.children().get(2).children().getFirst().color());
        assertEquals("¤ 售价 [250.00 金币]",plain(ChestTitle.of("¤","售价", amount)));
        assertThrows(IllegalArgumentException.class, () -> ChestTitle.of("¤","售价",
                Component.text("安全").append(Component.text("\n异常"))));
        assertThrows(IllegalArgumentException.class, () -> ChestTitle.of("¤","售价",
                Component.text("安全").append(Component.text("] [异常"))));
    }
}
