package cn.hotcoco.api.ui;

import cn.hotcoco.api.internal.ui.LocalSkins;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import static cn.hotcoco.api.ui.UiText.*;
import static net.kyori.adventure.text.format.TextDecoration.BOLD;

/** 说明和操作来自同一份绑定。没有绑定的按键不会触发其他功能。 */
public final class UiButton {
    private static final List<UiClick> SPECIAL_KEYS = List.of(UiClick.SHIFT_LEFT, UiClick.SHIFT_RIGHT);

    public record Binding(String hint, UiSound sound, Consumer<Player> action) {
        public Binding {
            if (hint.isBlank()) throw new IllegalArgumentException("请填写操作说明");
            Objects.requireNonNull(sound);
            Objects.requireNonNull(action);
        }
    }

    private final Material material;
    private final UUID skinId;
    private final ItemStack template;
    private final Component name;
    private final List<Component> lore;
    private final int descriptionLines;
    private final Map<UiClick, Binding> actions;
    private final boolean locked;

    private UiButton(Builder builder) {
        material = builder.material;
        skinId = builder.skinId;
        template = builder.template;
        name = normal(builder.name);
        actions = Map.copyOf(builder.actions);
        locked = builder.disabled;
        var lines = new ArrayList<>(builder.lines);
        descriptionLines = lines.size();
        if ((!actions.isEmpty() || locked) && !lines.isEmpty()) lines.add(Component.empty());
        Binding left = actions.get(UiClick.LEFT);
        Binding right = actions.get(UiClick.RIGHT);
        boolean shared = left != null && right != null && left.hint().equals(right.hint());
        if (left != null) lines.add(right == null || shared ? click(left.hint()) : action(UiClick.LEFT, left.hint()));
        if (right != null && !shared) {
            lines.add(left == null ? normal(Component.text("右击" + right.hint(), BODY)) : action(UiClick.RIGHT, right.hint()));
        }
        for (UiClick key : SPECIAL_KEYS) {
            var binding = actions.get(key);
            if (binding != null) lines.add(action(key, binding.hint()));
        }
        if (actions.isEmpty() && !locked && !builder.muted.isEmpty()) {
            lines.add(UiText.locked(builder.muted.values().iterator().next()));
        }
        if (locked) lines.add(UiText.locked(builder.reason));
        lore = List.copyOf(lines);
    }

    public static Builder of(Material material, String symbol, String title) {
        return of(material, symbol, title, UiTone.defaultTitle(material, title));
    }

    public static Builder of(Material material, String symbol, String title, UiTone tone) {
        return new Builder(material, null, UiText.title(symbol, title, tone));
    }

    /** 可用于商品、带自定义模型的物品及玩家头颅。构建时复制原物品，不修改背包里的原件。 */
    public static Builder of(ItemStack original, String symbol, String title, UiTone tone) {
        return new Builder(original.getType(), original.clone(), UiText.title(symbol, title, tone));
    }

    static Builder guide(String title, UiBrand brand) {
        if (brand == null) return of(Material.BOOK, "✦", title, UiTone.ARCHIVE);
        var name = Component.text("✦ ", brand.primary)
                .append(Component.text(title, UiTone.ARCHIVE.color))
                .decorate(BOLD);
        return new Builder(Material.BOOK, null, name);
    }

    public static Builder player(PlayerChoice player) {
        var dot = Component.text(player.online() ? "● " : "○ ",
                player.online() ? UiTone.SUCCESS.color : LABEL);
        return new Builder(Material.PLAYER_HEAD, null, dot.append(Component.text(player.name(),
                UiTone.PLAYER.color).decorate(BOLD)))
                .skin(player.id());
    }

    /** 仅合并说明正文，原按钮的材质、名称、按键与声音保持一致。 */
    public UiButton withGuide(UiButton explanation) {
        Objects.requireNonNull(explanation);
        if (this == explanation) return this;
        var lines = new ArrayList<Component>();
        lines.addAll(lore.subList(0, descriptionLines));
        if (!lines.isEmpty()) lines.add(Component.empty());
        lines.add(explanation.name);
        lines.addAll(explanation.lore.subList(0, explanation.descriptionLines));
        return new UiButton(this, lines);
    }

    private UiButton(UiButton source, List<Component> lines) {
        material = source.material;
        skinId = source.skinId;
        template = source.template;
        name = source.name;
        actions = source.actions;
        locked = source.locked;
        descriptionLines = lines.size();
        if (source.lore.size() > source.descriptionLines) {
            if (source.descriptionLines == 0) lines.add(Component.empty());
            lines.addAll(source.lore.subList(source.descriptionLines, source.lore.size()));
        }
        lore = List.copyOf(lines);
    }

    public UUID skinId() { return skinId; }
    public Material material() { return material; }
    public Component name() { return name; }
    public List<Component> lore() { return lore; }
    public Binding binding(UiClick click) { return actions.get(click); }
    public boolean locked() { return locked; }

    /** 返回独立副本，框架仅将它作为展示物。 */
    public ItemStack display() {
        ItemStack stack = template == null ? new ItemStack(material) : template.clone();
        var meta = stack.getItemMeta();
        if (skinId != null && meta instanceof org.bukkit.inventory.meta.SkullMeta skull) {
            LocalSkins.apply(skull, skinId);
        }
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
        private UUID skinId;
        private boolean disabled;
        private String reason;

        private Builder(Material material, ItemStack template, Component name) {
            this.material = Objects.requireNonNull(material);
            this.template = template;
            this.name = name;
        }

        /** 以明确的 UUID 查找玩家皮肤，绝不根据物品名称推测身份。 */
        public Builder skin(UUID id) {
            if (material != Material.PLAYER_HEAD) throw new IllegalArgumentException("只有玩家头颅可以指定皮肤");
            skinId = Objects.requireNonNull(id);
            return this;
        }

        public Builder badge(String value) { return badge(value, LABEL); }

        public Builder badge(String value, net.kyori.adventure.text.format.TextColor color) {
            name = name.append(Component.text(" " + value, color)
                    .decoration(BOLD, false));
            return this;
        }

        public Builder line(Component line) { lines.add(normal(line)); return this; }
        public Builder description(String value) { return line(note(value)); }
        public Builder field(String label, String value) {
            // 兼容旧税率卡的“当前 5%”。普通进度的百分数仍是白色。
            if (UiTone.WEALTH.color.equals(name.color()) && label.equals("当前") && value.endsWith("%")) {
                return field(label, UiValue.MONEY, value);
            }
            return line(UiText.field(label, value));
        }
        public Builder field(String label, UiValue type, String value) { return field(label, type.text(value)); }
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
            return left(hint, GuideBook.show(name, List.copyOf(lines), feature)).build();
        }

        public UiButton build() { return new UiButton(this); }
    }
}
