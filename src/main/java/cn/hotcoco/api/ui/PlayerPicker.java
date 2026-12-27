package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** 只传选择结果，不给离线玩家创建实体。未指定候选名单时使用本服记录。 */
public final class PlayerPicker {
    private final Component title;
    private final String hint;
    private final UiButton guide;
    private final Consumer<Player> back;
    private final Consumer<Player> home;
    private final BiConsumer<Player, PlayerChoice> selected;
    private final List<PlayerChoice> candidates;
    private final Predicate<Player> access;

    private PlayerPicker(Builder builder) {
        title = builder.title;
        hint = builder.hint;
        guide = builder.guide;
        back = builder.back;
        home = builder.home;
        selected = builder.selected;
        candidates = builder.candidates;
        access = builder.access;
    }

    public static Builder builder(Consumer<Player> back, Consumer<Player> home,
                                  BiConsumer<Player, PlayerChoice> selected) {
        return new Builder(back, home, selected);
    }

    public Component title() { return title; }
    public String hint() { return hint; }
    public UiButton guide() { return guide; }
    public Consumer<Player> back() { return back; }
    public Consumer<Player> home() { return home; }
    public BiConsumer<Player, PlayerChoice> selected() { return selected; }
    public boolean usesServerList() { return candidates == null; }
    public List<PlayerChoice> candidates() { return candidates == null ? List.of() : candidates; }
    public Predicate<Player> access() { return access; }

    public static final class Builder {
        private Component title = Component.text("选择玩家");
        private String hint = "选择这位玩家";
        private UiButton guide;
        private final Consumer<Player> back;
        private final Consumer<Player> home;
        private final BiConsumer<Player, PlayerChoice> selected;
        private List<PlayerChoice> candidates;
        private Predicate<Player> access = player -> true;

        private Builder(Consumer<Player> back, Consumer<Player> home, BiConsumer<Player, PlayerChoice> selected) {
            this.back = Objects.requireNonNull(back);
            this.home = Objects.requireNonNull(home);
            this.selected = Objects.requireNonNull(selected);
        }

        public Builder title(Component value) { title = Objects.requireNonNull(value); return this; }
        /** 可按业务定制说明，未填写时由 API 提供搜索和选择说明。 */
        public Builder guide(UiButton value) { guide = Objects.requireNonNull(value).asBook(); return this; }
        public Builder hint(String value) {
            if (value.isBlank()) throw new IllegalArgumentException("请说明选择后的操作");
            hint = value;
            return this;
        }
        public Builder candidates(Collection<PlayerChoice> values) { candidates = List.copyOf(values); return this; }
        public Builder access(Predicate<Player> test) { access = Objects.requireNonNull(test); return this; }
        public PlayerPicker build() { return new PlayerPicker(this); }
    }
}
