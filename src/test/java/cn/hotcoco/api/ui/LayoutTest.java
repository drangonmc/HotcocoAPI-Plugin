package cn.hotcoco.api.ui;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class LayoutTest {
    @Test void sixRowsHaveFourBySevenFreeAndFixedLandmarks() {
        var layout = ChestLayout.rows(6);
        assertEquals(54, layout.size());
        assertEquals(4, layout.topCenter());
        assertEquals(49, layout.bottomCenter());
        assertEquals(45, layout.previous());
        assertEquals(53, layout.next());
        var cells = layout.content(Set.of());
        assertEquals(28, cells.size());
        assertEquals(10, cells.getFirst());
        assertEquals(43, cells.getLast());
        assertTrue(cells.stream().noneMatch(layout::border));
        assertEquals(26, IntStream.range(0,54).filter(layout::border).count());
        assertEquals(27, layout.content(Set.of(10, 4, 8)).size());
    }

    @Test void pageControlsDependOnUsableCellsAndAdjustAfterRemoval() {
        var first = Page.of(28, 28, 1);
        assertFalse(first.multiple());
        assertFalse(Page.of(0, 28, 3).multiple());
        assertEquals(1, Page.of(28, 28, 2).number());
        var second = Page.of(29, 28, 2);
        assertTrue(second.multiple());
        assertTrue(second.hasPrevious());
        assertFalse(second.hasNext());
        assertEquals(28, second.start());
        assertEquals(29, second.end());
        assertEquals(2, Page.of(28, 27, 1).pages());
        assertEquals(2, Page.of(2, 1, Integer.MAX_VALUE).number());
        assertEquals(Integer.MAX_VALUE, Page.of(Integer.MAX_VALUE, 28, Integer.MAX_VALUE).end());
        assertThrows(IllegalArgumentException.class, () -> Page.of(1,0,1));
    }

    @Test void confirmationLeavesTwoEmptySpacers() {
        var layout = ChestLayout.rows(3);
        assertEquals(List.of(11, 13, 15), List.of(ChestLayout.CONFIRM, ChestLayout.SUBJECT, ChestLayout.CANCEL));
        assertEquals(22, layout.bottomCenter());
        assertEquals(20, IntStream.range(0,27).filter(layout::border).count());
        assertThrows(IllegalArgumentException.class, () -> ChestLayout.rows(7));
    }
}
