package cn.hotcoco.api.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 槽位均从 0 开始。六行主菜单的第一个内部位置是 10，即服主看到的第 11 格。 */
public record ChestLayout(int rows) {
    public static final int BACK = 0, TOP_CENTER = 4, BELL = 8, FIRST = 10;
    /** 顶中功能位。 */
    public static final int FEATURE = TOP_CENTER;
    public static final int CONFIRM = 11, SUBJECT = 13, CANCEL = 15;
    public static final ChestLayout STANDARD = new ChestLayout(6);
    public static final ChestLayout DIALOG = new ChestLayout(3);

    public ChestLayout {
        if (rows < 3 || rows > 6) throw new IllegalArgumentException("带边框的箱子支持 3 至 6 行");
    }

    public static ChestLayout rows(int rows) { return new ChestLayout(rows); }
    public int size() { return rows * 9; }
    public int topCenter() { return TOP_CENTER; }
    /** 默认说明位。指定其他位置时请查询 ChestMenu.guideSlot()。 */
    public int guide() { return topCenter(); }
    public int bottomCenter() { return size() - 5; }
    public int previous() { return size() - 9; }
    public int next() { return size() - 1; }

    public boolean border(int slot) {
        check(slot);
        return slot < 9 || slot >= previous() || slot % 9 == 0 || slot % 9 == 8;
    }

    public void check(int slot) {
        if (slot < 0 || slot >= size()) throw new IllegalArgumentException("槽位超出界面范围 " + slot);
    }

    public List<Integer> content(Set<Integer> occupied) {
        var cells = new ArrayList<Integer>((rows - 2) * 7);
        for (int slot = FIRST; slot < previous(); slot++) {
            if (!border(slot) && !occupied.contains(slot)) cells.add(slot);
        }
        return List.copyOf(cells);
    }
}
