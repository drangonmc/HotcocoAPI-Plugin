package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import static cn.hotcoco.api.ui.UiText.*;

/** 说明和操作来自同一份绑定。没有绑定的按键不会触发其他功能。 */
public final class UiButton {
    public record Binding(String hint, UiSound sound, Consumer<Player> action) {
        public Binding {
            if (hint.isBlank()) throw new IllegalArgumentException("请填写操作说明");
            Objects.requireNonNull(sound);
            Objects.requireNonNull(action);
        }
    }

    private final Material material;
    private final ItemStack template;
    private final Component name;
    private final List<Component> lore;
    private final Map<UiClick, Binding> actions;
    private final boolean locked;
    private final boolean guide;

    private UiButton(Builder builder) {
        material = builder.material;
        template = builder.template;
        name = normal(builder.name);
        actions = Map.copyOf(builder.actions);
        locked = builder.disabled;
        guide = builder.guide;
        var lines = new ArrayList<>(builder.lines);
        if ((!actions.isEmpty() || locked) && !lines.isEmpty()) lines.add(Component.empty());
        for (UiClick key : UiClick.values()) {
            Binding binding = actions.get(key);
            if (binding != null) lines.add(action(key, binding.hint()));
            else if (builder.muted.containsKey(key)) {
                lines.add(Component.text("▍ " + key.label + " ▸ " + builder.muted.get(key), LABEL));
            }
        }
        if (locked) lines.add(UiText.locked(builder.reason));
        lore = List.copyOf(lines);
    }

    public static Builder of(Material material, String symbol, String title) {
        return of(material, symbol, title, UiTone.INFO);
    }

    public static Builder of(Material material, String symbol, String title, UiTone tone) {
        return new Builder(material, null, UiText.title(symbol, title, tone));
    }

    /** 可用于商品、带自定义模型的物品及玩家头颅。构建时复制原物品，不修改背包里的原件。 */
    public static Builder of(ItemStack original, String symbol, String title, UiTone tone) {
        return new Builder(original.getType(), original.clone(), UiText.title(symbol, title, tone));
    }

    static Builder player(PlayerChoice player) {
        var dot = Component.text(player.online() ? "● " : "○ ",
                player.online() ? UiTone.SUCCESS.color : LABEL);
        return new Builder(Material.PLAYER_HEAD, null, dot.append(Component.text(player.name(),
                player.online() ? UiTone.PLAYER.color : NOTE).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD)));
    }

    /** 旧入口仍响应原按键。只替换展示材质，锁定原因和提示不变。 */
    private UiButton(UiButton original) {
        material = Material.BOOK;
        template = null;
        guide = true;
        locked = original.locked;
        name = original.name.append(Component.text(" [功能说明]", LABEL)
                .decoration(net.kyori.adventure.text.format.TextDecoration.BOLD, false));
        actions = original.actions;
        lore = original.lore;
    }

    UiButton asBook() {
        if (guide) return this;
        if (locked || !actions.isEmpty()) return new UiButton(this);
        var builder = new Builder(Material.BOOK, null, name).badge("[功能说明]");
        builder.lines.addAll(lore);
        return builder.asBook("在聊天栏查看完整说明", null);
    }


    public Material material() { return material; }
    public Component name() { return name; }
    public List<Component> lore() { return lore; }
    public Binding binding(UiClick click) { return actions.get(click); }
    public boolean locked() { return locked; }

    /** 返回独立副本，框架仅将它作为展示物。 */
    public ItemStack display() {
        ItemStack stack = template == null ? new ItemStack(material) : template.clone();
        var meta = stack.getItemMeta();
        meta.displayName(name);
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    public static final class Builder {
        private final Material material;
        private final ItemStack template;
        private Component name;
        private final List<Component> lines = new ArrayList<>();
        private final EnumMap<UiClick, Binding> actions = new EnumMap<>(UiClick.class);
        private final EnumMap<UiClick, String> muted = new EnumMap<>(UiClick.class);
        private boolean disabled;
        private boolean guide;
        private String reason;

        private Builder(Material material, ItemStack template, Component name) {
            this.material = Objects.requireNonNull(material);
            this.template = template;
            this.name = name;
        }

        public Builder badge(String value) { return badge(value, LABEL); }

        public Builder badge(String value, net.kyori.adventure.text.format.TextColor color) {
            name = name.append(Component.text(" " + value, color)
                    .decoration(net.kyori.adventure.text.format.TextDecoration.BOLD, false));
            return this;
        }

        public Builder line(Component line) { lines.add(normal(line)); return this; }
        public Builder description(String value) { return line(note(value)); }
        public Builder field(String label, String value) { return line(UiText.field(label, value)); }
        public Builder field(String label, Component value) { return line(UiText.field(label, value)); }
        public Builder left(String hint, Consumer<Player> action) { return on(UiClick.LEFT, hint, UiSound.CLICK, action); }
        public Builder right(String hint, Consumer<Player> action) { return on(UiClick.RIGHT, hint, UiSound.CLICK, action); }

        public Builder on(UiClick key, String hint, UiSound sound, Consumer<Player> action) {
            if (disabled || muted.containsKey(key) || actions.containsKey(key)) {
                throw new IllegalArgumentException("同一按键不能重复绑定，锁定项不能执行操作");
            }
            actions.put(key, new Binding(hint, sound, action));
            return this;
        }

        public Builder muted(UiClick key, String reason) {
            if (actions.containsKey(key)) throw new IllegalArgumentException("此按键已启用");
            muted.put(key, reason);
            return this;
        }

        public UiButton locked(String reason) {
            if (reason.isBlank()) throw new IllegalArgumentException("请填写不可操作原因");
            disabled = true;
            this.reason = reason;
            actions.clear();
            muted.clear();
            return build();
        }

        UiButton asBook(String hint, String feature) {
            guide = true;
            return left(hint, GuideBook.show(name, List.copyOf(lines), feature)).build();
        }

        public UiButton build() { return new UiButton(this); }
    }
}
