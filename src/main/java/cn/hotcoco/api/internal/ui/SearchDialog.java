package cn.hotcoco.api.internal.ui;

import cn.hotcoco.api.text.Gradient;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** 使用原版对话框返回输入，不监听聊天，不覆盖任何命令。 */
record SearchDialog(Plugin owner, String token, BiConsumer<Player, String> submit, Consumer<Player> cancel) {
    static final String FIELD = "keyword";

    SearchDialog(Plugin owner, BiConsumer<Player, String> submit, Consumer<Player> cancel) {
        this(owner, UUID.randomUUID().toString(), submit, cancel);
    }

    Key id(boolean accept) {
        return Key.key("hotcoco", "search/" + token + (accept ? "/apply" : "/back"));
    }

    Dialog create(String title, String initial) {
        var input = DialogInput.text(FIELD, Component.text("关键词")).initial(initial).maxLength(64).width(220).build();
        var base = DialogBase.builder(Gradient.BRAND.text(title)).pause(false).canCloseWithEscape(true)
                .inputs(List.of(input)).afterAction(DialogBase.DialogAfterAction.CLOSE).build();
        return Dialog.create(factory -> factory.empty().base(base)
                .type(DialogType.confirmation(button("搜索", true), button("返回", false))));
    }

    private ActionButton button(String text, boolean accept) {
        return ActionButton.builder(Component.text(text)).width(105)
                .action(DialogAction.customClick(id(accept), null)).build();
    }
}
