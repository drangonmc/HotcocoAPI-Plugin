package cn.hotcoco.api.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GradientTest {
    @Test void usesAllStopsAndIncludesBothEnds() {
        var stops = new int[]{0x000000, 0xFF0000, 0xFFFFFF};
        var colors = Gradient.of(stops);
        stops[0] = 0x808080;
        Component result = colors.text("热可可商店");
        assertEquals(java.util.List.of(0, 0x800000, 0xFF0000, 0xFF8080, 0xFFFFFF),
                result.children().stream().map(c -> c.color().value()).toList());
        assertEquals(0x38BDF8, Gradient.BRAND.text("茶").color().value());
        assertEquals(Component.empty(), colors.text(""));
    }

    @Test void keepsEmojiAccentsAndLiteralFormattingTogether() {
        var value = Gradient.hex("#38BDF8", "#818CF8").text("a\u0301👨‍👩‍👧‍👦茶");
        assertEquals(java.util.List.of("a\u0301", "👨‍👩‍👧‍👦", "茶"),
                value.children().stream().map(c -> ((TextComponent) c).content()).toList());
        assertEquals(0x818CF8, value.children().getLast().color().value());
        var plain = Gradient.of(123, 123).text("<red>玩家 &a");
        assertEquals("<red>玩家 &a", ((TextComponent) plain).content());
        assertTrue(plain.children().isEmpty());
    }

    @Test void longTextHasBoundedSegmentsAndNoContentLoss() {
        String input = "热可可 e\u0301和🚀 ".repeat(700);
        Component output = Gradient.BRAND.text(input);
        assertTrue(output.children().size() <= 256);
        assertEquals(input, output.children().stream().map(c -> ((TextComponent) c).content())
                .collect(java.util.stream.Collectors.joining()));
        assertEquals(0x818CF8, output.children().getLast().color().value());
    }

    @Test void rejectsMalformedColorsWithoutImplicitTruncation() {
        assertThrows(IllegalArgumentException.class, () -> Gradient.hex("#123456", "#FE0"));
        assertThrows(IllegalArgumentException.class, () -> Gradient.of(0x1000000, 42));
        assertThrows(IllegalArgumentException.class, () -> Gradient.of(42));
    }
}
