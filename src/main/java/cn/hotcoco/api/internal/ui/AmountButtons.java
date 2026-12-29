package cn.hotcoco.api.internal.ui;

import cn.hotcoco.api.ui.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.function.BiConsumer;

/** 具体的数值、倍率和按钮行为每个窗口独立。永远只重画这一行。 */
final class AmountButtons {
    private AmountButtons() {}

    static UiButton button(AmountRow current, int offset, BiConsumer<Player, AmountRow> update) {
        var next = current.press(offset);
        var value = current.isMoney() ? UiValue.MONEY : UiValue.NORMAL;
        if (offset == 0) {
            Material icon = current.factor() == 1 ? Material.GOLD_NUGGET
                    : current.factor() < 100 ? Material.GOLD_INGOT : Material.GOLD_BLOCK;
            var center = UiButton.of(icon, "×", current.label() + " · " + current.formatted(), current.isMoney() ? UiTone.WEALTH : UiTone.ARCHIVE)
                    .field("当前倍率", "×" + current.factor())
                    .field("允许范围", value, current.minimum().toPlainString() + " ~ " + current.maximum().toPlainString())
                    .description("左侧减少，右侧增加。修改草稿不会直接提交。");
            if (next == current) return center.build();
            return center.on(UiClick.LEFT, "切换为 ×" + next.factor(), UiSound.CHANGE, p -> update.accept(p, next)).build();
        }
        boolean add = offset > 0;
        String label = add ? "增加" : "减少";
        if (next == current) {
            return UiButton.of(Material.GRAY_STAINED_GLASS_PANE, add ? "+" : "−", label, UiTone.MUTED)
                    .locked(add ? "已达上限" : "已达下限");
        }
        BigDecimal difference = next.value().subtract(current.value()).abs().stripTrailingZeros();
        String delta = difference.toPlainString();
        var tone = add ? UiTone.ACTION : UiTone.DANGER;
        Material pane = add ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
        String title = (delta + " " + current.unit()).stripTrailing();
        String symbol = add ? "+" : "−";
        // 堆叠数只标出本次能实际调整的整数，不把 0.01 或 100 显示为错误的 1 或 64。
        boolean stackable = difference.scale() <= 0 && difference.compareTo(BigDecimal.ONE) > 0
                && difference.compareTo(BigDecimal.valueOf(64)) <= 0;
        var button = stackable ? UiButton.of(new ItemStack(pane, difference.intValueExact()), symbol, title, tone)
                : UiButton.of(pane, symbol, title, tone);
        return button
                .field("调整后", value.text(next.value().toPlainString(), next.unit().isEmpty() ? "" : " " + next.unit()))
                .on(UiClick.LEFT, label + " " + delta, UiSound.CHANGE, p -> update.accept(p, next)).build();
    }
}
