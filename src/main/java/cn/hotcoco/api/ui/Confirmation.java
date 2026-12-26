package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** 明确具体操作和代价。确认前重新检查资格，执行方仍需原子核对库存、价格与权限。 */
public record Confirmation(Component title, UiButton subject, Consumer<Player> back,
                           Consumer<Player> home, Predicate<Player> allowed,
                           Consumer<Player> confirm, Consumer<Player> cancel) {
    public Confirmation {
        Objects.requireNonNull(title);
        Objects.requireNonNull(subject);
        Objects.requireNonNull(back);
        Objects.requireNonNull(home);
        Objects.requireNonNull(allowed);
        Objects.requireNonNull(confirm);
        Objects.requireNonNull(cancel);
        for (var click : UiClick.values()) {
            if (subject.binding(click) != null) throw new IllegalArgumentException("确认框中间只展示待确认操作");
        }
    }

    public ChestMenu menu() {
        return ChestMenu.confirmation(title, back, home)
                .button(ChestLayout.CONFIRM, UiButton.of(Material.LIME_DYE, "✓", "确认执行", UiTone.SUCCESS)
                        .on(UiClick.LEFT, "确认中间所示操作", UiSound.CONFIRM, confirm).build())
                .button(ChestLayout.SUBJECT, subject)
                .button(ChestLayout.CANCEL, UiButton.of(Material.RED_DYE, "✕", "取消操作", UiTone.DANGER)
                        .on(UiClick.LEFT, "放弃本次操作", UiSound.CANCEL, cancel).build())
                .access(allowed).build();
    }
}
