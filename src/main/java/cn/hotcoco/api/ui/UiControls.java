package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

import static cn.hotcoco.api.ui.UiClick.*;
import static cn.hotcoco.api.ui.UiTone.*;
import static net.kyori.adventure.text.Component.text;

/** 常用入口只负责外观和绑定。业务数据与排序、筛选、交易规则仍由接入插件决定。 */
public final class UiControls {
    private static final Duration EXPIRY_NOTICE = Duration.ofMinutes(30);

    private UiControls() {}

    /** 小于 30 分钟才临期。只影响显示，不修改截止时间或交易资格。 */
    public static boolean expiring(Duration remaining) {
        return remaining.compareTo(EXPIRY_NOTICE) < 0;
    }

    public static UiButton sort(List<String> choices, int current, boolean descending,
                                Consumer<Player> next, Consumer<Player> reverse, Consumer<Player> reset) {
        var button = UiButton.of(Material.COMPARATOR, "↕", "排序设置", NAVIGATION).badge("[列表视图]")
                .description("调整列表的排序方式和顺序");
        if (current < 0 || current >= choices.size()) throw new IllegalArgumentException("当前排序项不存在");
        for (int i = 0; i < choices.size(); i++) {
            if (i == current) {
                button.line(text("▸ ", NAVIGATION.color).append(text(choices.get(i), UiText.VALUE))
                        .append(text(" ●", SUCCESS.color)));
            } else button.line(text("· " + choices.get(i), UiText.LABEL));
        }
        button.field("当前方向", text(descending ? "↓ 降序" : "↑ 升序", UiText.VALUE))
                .on(LEFT, "切换排序方式", UiSound.CHANGE, next)
                .on(RIGHT, "切换排序方向", UiSound.CHANGE, reverse);
        if (reset != null) button.on(SHIFT_LEFT, "重置默认排序", UiSound.CHANGE, reset);
        return button.build();
    }

    public static UiButton search(String label, String keyword, int matches, Consumer<Player> edit, Consumer<Player> clear) {
        return query(Material.SPYGLASS, "⌕", label, keyword, matches, "输入搜索关键词", edit, clear);
    }

    public static UiButton filter(String condition, int matches, Consumer<Player> edit, Consumer<Player> clear) {
        return query(Material.HOPPER, "▽", "筛选条件", condition, matches, "修改筛选条件", edit, clear);
    }

    private static UiButton query(Material icon, String symbol, String label, String condition, int matches,
                                  String action, Consumer<Player> edit, Consumer<Player> clear) {
        var button = UiButton.of(icon, symbol, label, NAVIGATION)
                .field("当前条件", text(condition.isBlank() ? "全部" : "“" + condition + "”", UiText.VALUE)
                        .append(text("  (命中 ", UiText.LABEL)).append(text(matches, UiText.VALUE))
                        .append(text(" 条)", UiText.LABEL)))
                .on(LEFT, action, UiSound.SEARCH, edit);
        if (condition.isBlank()) button.muted(RIGHT, "暂无条件可清除");
        else button.on(RIGHT, "清空当前条件", UiSound.CHANGE, clear);
        return button.build();
    }

    public static UiButton bell(String summary, Consumer<Player> show) {
        return UiButton.of(Material.BELL, "♢", "提醒", DANGER).description(summary)
                .on(LEFT, "查看提醒", UiSound.NOTICE, show).build();
    }

    public static UiButton category(Material icon, String name, String description, int count, boolean selected,
                                    Consumer<Player> choose, Consumer<Player> refresh) {
        var button = UiButton.of(icon, "◆", name, selected ? NAVIGATION : ARCHIVE)
                .badge("(" + count + ")").description(description);
        if (selected) {
            button.line(text("● 正在浏览此分类", SUCCESS.color))
                    .on(RIGHT, "刷新当前分类列表", UiSound.CHANGE, refresh);
        } else button.on(LEFT, "浏览此分类", UiSound.CHANGE, choose);
        return button.build();
    }

    public static UiButton toggle(Material icon, String title, String description, boolean enabled,
                                  String sound, Consumer<Player> toggle, Consumer<Player> changeSound) {
        var button = UiButton.of(icon, "✦", title, NAVIGATION).badge("[个人偏好]").description(description)
                .field("当前状态", text(enabled ? "● 已开启" : "○ 已关闭", enabled ? SUCCESS.color : UiText.LABEL))
                .on(LEFT, (enabled ? "关闭" : "开启") + title, UiSound.CHANGE, toggle);
        if (changeSound != null) button.field("提醒音效", sound).on(RIGHT, "切换提醒音效", UiSound.NOTICE, changeSound);
        return button.build();
    }

    /** 将绝对目标值交给回调。在边界处钳制大步进，不会越界。 */
    public static UiButton stepper(Material icon, String title, int value, int min, int max, String unit,
                                   String estimate, java.util.function.BiConsumer<Player, Integer> change) {
        if (value < min || value > max) throw new IllegalArgumentException("当前数值超出范围");
        var button = UiButton.of(icon, "↕", title, NAVIGATION).badge("[参数调节]")
                .field("当前数值", UiValue.NORMAL.text(Integer.toString(value), " " + unit)
                        .append(text("  (范围 ", UiText.LABEL)).append(text(min + " ~ " + max, UiText.VALUE))
                        .append(text(")", UiText.LABEL)));
        if (!estimate.isBlank()) button.field("预计费用", estimate);
        for (var key : UiClick.values()) {
            int offset = switch (key) {
                case LEFT -> 1;
                case RIGHT -> -1;
                case SHIFT_LEFT -> 10;
                case SHIFT_RIGHT -> -10;
            };
            int target = Math.clamp((long) value + offset, min, max);
            if (target == value) button.muted(key, offset > 0 ? "已达上限" : "已达下限");
            else button.on(key, (offset > 0 ? "增加 " : "减少 ") + Math.abs(target - value) + " " + unit,
                    UiSound.CHANGE, player -> change.accept(player, target));
        }
        return button.build();
    }

    /** 返回构建器，以便市场接入自己的确认、详情及收藏逻辑。 */
    public static UiButton.Builder product(ItemStack sample, String name, int amount, String price,
                                           String each, String seller, String remaining) {
        return product(sample, name, amount, price, each, seller, remaining, ARCHIVE, false);
    }

    /** 由业务提供真实剩余时长，不解析已经取整或翻译过的显示文字。 */
    public static UiButton.Builder product(ItemStack sample, String name, int amount, String price,
                                           String each, String seller, String remaining, UiTone role, Duration timeLeft) {
        return product(sample, name, amount, price, each, seller, remaining, role, expiring(timeLeft));
    }

    private static UiButton.Builder product(ItemStack sample, String name, int amount, String price,
                                            String each, String seller, String remaining, UiTone role, boolean urgent) {
        var cost = UiValue.forField("出售价格", price).text(price);
        if (!each.isBlank()) {
            cost = cost.append(text("  (", UiText.LABEL)).append(UiValue.forField("单价", each).text(each)).append(text(")", UiText.LABEL));
        }
        return UiButton.of(sample, "◆", name, urgent ? DANGER : role).badge("×" + amount)
                .field("出售价格", cost)
                .field("上架卖家", UiValue.PLAYER, seller)
                .field("剩余时间", urgent ? UiValue.DANGER : UiValue.NORMAL, remaining);
    }

    public static UiButton.Builder destination(Material icon, String name, String world, String coordinates,
                                               String access, boolean open) {
        return UiButton.of(icon, "⌂", name, TRAVEL).badge("[" + world + "]")
                .field("坐标位置", UiValue.NORMAL, coordinates).field("访问权限", text(access, open ? SUCCESS.color : WARNING.color));
    }

    public static UiButton.Builder member(PlayerChoice player, String role, String location) {
        var button = UiButton.player(player);
        if (!role.isBlank()) button.badge("[" + role + "]");
        return button.field("在线状态", text(player.online() ? "当前在线" : "当前离线",
                player.online() ? SUCCESS.color : UiText.LABEL)
                .append(text(location.isEmpty() ? "" : " · " + location, UiText.LABEL)));
    }

    public static UiButton danger(Material icon, String name, String warning, String disabledReason,
                                  Consumer<Player> openConfirmation) {
        var button = UiButton.of(icon, "⚠", name, DANGER).badge("[高危操作]").line(text(warning, WARNING.color));
        if (!disabledReason.isBlank()) return button.locked(disabledReason);
        return button.on(SHIFT_RIGHT, "打开二次确认", UiSound.CLICK, openConfirmation).build();
    }
}
