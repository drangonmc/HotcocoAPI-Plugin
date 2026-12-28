package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class AmountRowTest {
    private static BigDecimal n(String text) { return new BigDecimal(text); }

    @Test void moneyIsExactAndTheMultiplierOnlyAffectsFutureClicks() {
        var row = AmountRow.of("金额", "金币", n("250.00"), n("0.01"), n("500.00"))
                .steps(n("0.01"), n("1"), n("10"));
        assertEquals(n("249.99"), row.press(-1).value());
        assertEquals(n("250.01"), row.press(1).value());
        assertEquals(n("240.00"), row.press(-3).value());
        assertEquals(n("260.00"), row.press(3).value());
        var timesTen = row.press(0);
        assertEquals(10, timesTen.factor());
        assertEquals(row.value(), timesTen.value());
        assertEquals(n("250.10"), timesTen.press(1).value());
        assertEquals(n("500.00"), timesTen.press(0).press(3).value());
        assertEquals(n("0.01"), timesTen.press(0).press(-3).value());
        assertEquals(1, timesTen.press(0).press(0).factor());
        assertEquals(n("250.00"), row.value());
    }

    @Test void blocksOutOfRangeTargetsAndReservesOnlyOneRow() {
        var quantity = AmountRow.of("数量","件", 1,1,64);
        assertSame(quantity,quantity.press(-1));
        assertEquals(51,quantity.press(3).value().intValueExact());
        var menu = ChestMenu.main(Component.text("捐款"))
                .amountRow(3, quantity, (p, state) -> {}).items(22, i -> null).build();
        assertEquals(21,menu.slots().size());
        assertEquals(2,menu.first().pages());
        assertTrue(menu.slots().stream().noneMatch(i -> i >= 19 && i <= 25));
        assertThrows(IllegalArgumentException.class, () -> quantity.steps(n("0"),n("1"),n("2")));
        assertThrows(IllegalArgumentException.class, () -> quantity.multipliers(1,0,10));
        assertThrows(IllegalArgumentException.class, () -> quantity.press(4));
        assertThrows(IllegalArgumentException.class, () -> ChestMenu.main(Component.text("X"))
                .amountRow(1,quantity,(p,s)->{}).build());
        assertThrows(IllegalArgumentException.class, () -> ChestMenu.main(Component.text("X"))
                .amountRow(3,quantity,(p,s)->{}).slots(10,22,25).build());
        assertThrows(IllegalArgumentException.class, () -> ChestMenu.main(Component.text("X"))
                .amountRow(3,quantity,(p,s)->{}).button(22,UiButton.of(org.bukkit.Material.BOOK,"✦","冲突").build()).build());
    }
}
