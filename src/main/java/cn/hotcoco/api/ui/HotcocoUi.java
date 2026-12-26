package cn.hotcoco.api.ui;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** 打开和回调均安排到观察者的实体调度器，避免在点击事件中直接切换背包。 */
public interface HotcocoUi {
    void open(Plugin owner, Player viewer, ChestMenu menu);
    void pick(Plugin owner, Player viewer, PlayerPicker picker);
    void search(Plugin owner, Player viewer, String title, String initial,
                BiConsumer<Player, String> submit, Consumer<Player> cancel);

    default void confirm(Plugin owner, Player viewer, Confirmation request) {
        open(owner, viewer, request.menu());
    }
}
