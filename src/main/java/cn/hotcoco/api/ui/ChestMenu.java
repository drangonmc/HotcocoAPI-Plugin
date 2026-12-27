package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/** 展示型箱子。固定功能与列表数据分离，翻页只生成本页的展示物。 */
public final class ChestMenu {
    public enum Kind { MAIN, CHILD, CONFIRM }

    private final Kind kind;
    private final Component title;
    private final ChestLayout layout;
    private final Map<Integer, UiButton> fixed;
    private final List<Integer> slots;
    private final Page first;
    private final UiButton guide;
    private final IntFunction<UiButton> renderer;
    private final java.util.function.Predicate<Player> access;

    private ChestMenu(Builder b) {
        kind = b.kind;
        String status = switch (kind) {
            case MAIN -> "主界面";
            case CHILD -> "功能";
            case CONFIRM -> "请核对";
        };
        if (b.renderer != null) status = b.total == 0 ? "暂无内容" : "共 " + b.total + " 条";
        title = ChestTitle.normalize(b.title, status, kind == Kind.CONFIRM);
        layout = b.layout;
        var buttons = new HashMap<>(b.fixed);
        UiButton intro = b.guide;
        // 兼容旧插件手动放置的普通书。搜索、分类等其他功能物品不移动。
        if (kind != Kind.CONFIRM && intro == null) {
            for (int slot : new int[]{layout.guide(), layout.topCenter()}) {
                UiButton old = buttons.get(slot);
                if (old != null && old.material() == Material.BOOK) {
                    intro = buttons.remove(slot);
                    break;
                }
            }
        }
        fixed = Map.copyOf(buttons);
        renderer = b.renderer;
        access = b.access;
        slots = b.order == null ? layout.content(fixed.keySet()) : b.order;
        if (b.total > 0 && slots.isEmpty()) throw new IllegalArgumentException("请为列表预留展示位置");
        for (int slot : slots) {
            if (layout.border(slot) || fixed.containsKey(slot)) throw new IllegalArgumentException("列表槽位与边框或固定入口冲突");
        }
        first = Page.of(b.total, Math.max(1, slots.size()), b.page);
        if (kind != Kind.CONFIRM && fixed.containsKey(layout.guide())) {
            throw new IllegalArgumentException("左下角用于说明书和上一页，请使用 guide(...) 设置说明");
        }
        if (first.multiple() && fixed.containsKey(layout.next())) {
            throw new IllegalArgumentException("多页菜单右下角用于下一页");
        }
        if (kind == Kind.CONFIRM) guide = null;
        else if (intro != null) guide = intro.asBook();
        else guide = GuideBook.standard(kind == Kind.MAIN, first.multiple());
    }

    /** 保留 0.4 的调用签名，原来的顶中介绍移到第一页左下角并转为普通书。 */
    public static Builder main(Component title, UiButton guide) {
        return main(title).guide(guide);
    }

    public static Builder main(Component title) {
        return new Builder(Kind.MAIN, title, ChestLayout.STANDARD, null, null);
    }

    public static Builder child(Component title, Consumer<Player> back, Consumer<Player> home) {
        return new Builder(Kind.CHILD, title, ChestLayout.STANDARD, back, home);
    }

    static Builder confirmation(Component title, Consumer<Player> back, Consumer<Player> home) {
        return new Builder(Kind.CONFIRM, title, ChestLayout.DIALOG, back, home);
    }

    public Kind kind() { return kind; }
    public Component title() { return title; }
    public ChestLayout layout() { return layout; }
    public Map<Integer, UiButton> fixed() { return fixed; }
    public List<Integer> slots() { return slots; }
    public Page first() { return first; }
    /** 首屏专用，确认框不提供说明书。 */
    public UiButton guide() { return guide; }
    public boolean showsGuide(int page) { return guide != null && page == 1; }
    public UiButton entry(int index) { return renderer.apply(index); }
    public boolean allowed(Player player) { return access.test(player); }

    public static final class Builder {
        private final Kind kind;
        private final Component title;
        private ChestLayout layout;
        private final Map<Integer, UiButton> fixed = new HashMap<>();
        private final UiButton bottom;
        private List<Integer> order;
        private int total;
        private int page = 1;
        private UiButton guide;
        private IntFunction<UiButton> renderer;
        private java.util.function.Predicate<Player> access = player -> true;

        private Builder(Kind kind, Component title, ChestLayout layout,
                        Consumer<Player> back, Consumer<Player> home) {
            this.kind = kind;
            this.title = Objects.requireNonNull(title);
            this.layout = layout;
            if (kind == Kind.MAIN) {
                bottom = UiButton.of(Material.HEART_OF_THE_SEA, "⌂", "返回主菜单")
                        .description("返回服务器主菜单")
                        .on(UiClick.LEFT, "点击执行 /cd", UiSound.BACK, player -> {
                            if (!player.performCommand("cd")) {
                                UiText.send(player, "菜单", UiTone.WARNING, "服务器未能打开 /cd，请联系服主。");
                            }
                        }).build();
            } else {
                button(ChestLayout.BACK, UiButton.of(Material.ARROW, "←", "返回上一级")
                        .on(UiClick.LEFT, "回到上一层界面", UiSound.BACK, back).build());
                bottom = UiButton.of(Material.NETHER_STAR, "✦", "返回主界面")
                        .on(UiClick.LEFT, "回到本插件主界面", UiSound.BACK, home).build();
            }
        }

        /** 普通菜单默认六行，确有需要时可改为三到六行。 */
        public Builder rows(int rows) {
            if (kind == Kind.CONFIRM) throw new IllegalStateException("确认框固定三行");
            layout = ChestLayout.rows(rows);
            return this;
        }

        /** 用 GuideBook.builder(...).build() 提供首页说明，无需自己占用分页格。 */
        public Builder guide(UiButton book) {
            if (kind == Kind.CONFIRM) throw new IllegalStateException("确认框不放说明书");
            guide = Objects.requireNonNull(book);
            return this;
        }

        public Builder button(int slot, UiButton button) {
            if (fixed.putIfAbsent(slot, Objects.requireNonNull(button)) != null) {
                throw new IllegalArgumentException("同一格只能有一个入口 " + slot);
            }
            return this;
        }

        /** 只用于与列表主题直接相关的入口，例如公会列表中的创建公会。 */
        public Builder leadingAction(UiButton button) { return button(ChestLayout.FIRST, button); }

        public Builder notification(UiButton bell) {
            if (kind != Kind.MAIN || bell.material() != Material.BELL) throw new IllegalArgumentException("主界面提醒请使用铃铛");
            return button(ChestLayout.BELL, bell);
        }

        public Builder slots(int... positions) {
            order = Arrays.stream(positions).boxed().toList();
            if (new HashSet<>(order).size() != order.size()) throw new IllegalArgumentException("列表槽位重复");
            return this;
        }

        /** renderer 的参数是从 0 开始的全局序号，必须只读已准备好的数据。 */
        public Builder items(int total, IntFunction<UiButton> renderer) {
            this.total = total;
            this.renderer = Objects.requireNonNull(renderer);
            return this;
        }

        public Builder page(int page) { this.page = page; return this; }

        /** 打开和每次点击前重新判断。 */
        public Builder access(java.util.function.Predicate<Player> test) {
            access = Objects.requireNonNull(test);
            return this;
        }

        public ChestMenu build() {
            for (int slot : fixed.keySet()) layout.check(slot);
            if (fixed.containsKey(layout.bottomCenter())) throw new IllegalArgumentException("底行中间为返回键");
            fixed.put(layout.bottomCenter(), bottom);
            try { return new ChestMenu(this); }
            finally { fixed.remove(layout.bottomCenter()); }
        }
    }
}
