package cn.hotcoco.api.internal;

import cn.hotcoco.api.text.Gradient;
import cn.hotcoco.api.ui.*;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** 管理员入口只查询状态和演示选人，不直接修改任何业务数据。 */
final class ApiMenus {
    private static final Component TITLE = Gradient.BRAND.text("HotcocoAPI · 管理面板");
    private static final Component PLAYERS = Gradient.BRAND.text("HotcocoAPI · 选择玩家");
    private final Plugin owner;
    private final DatabaseHub hub;
    private final HotcocoUi ui;
    private final String defaultSql;

    ApiMenus(Plugin owner, DatabaseHub hub, HotcocoUi ui, String defaultSql) {
        this.owner = owner;
        this.hub = hub;
        this.ui = ui;
        this.defaultSql = defaultSql;
    }

    private static boolean allowed(Player viewer) {
        return viewer.hasPermission("hotcocoapi.admin");
    }

    private UiButton statusBook() {
        var book = UiButton.of(Material.BOOK, "✦", "数据库状态").field("默认数据库", defaultSql);
        for (String status : hub.status()) book.description(status);
        return book.on(UiClick.LEFT, "重新检查并刷新状态", UiSound.CHANGE, this::refresh).build();
    }

    private void refresh(Player player) {
        var current = player.getOpenInventory().getTopInventory();
        hub.check(owner.getLogger());
        current.setItem(ChestLayout.FEATURE, statusBook().display());
        // 只更新仍在看的这本书，不重开窗口，也不在关闭菜单后抢回玩家视图。
        player.getScheduler().runDelayed(owner, task -> {
            if (allowed(player) && player.getOpenInventory().getTopInventory().getHolder(false) == current.getHolder(false)) {
                current.setItem(ChestLayout.FEATURE, statusBook().display());
            }
        }, null, 10L);
    }

    void main(Player viewer) {
        var refresh = statusBook();
        var select = UiButton.of(Material.PLAYER_HEAD, "●", "选人示范", UiTone.PLAYER)
                .description("按名字查找本服在线和离线玩家")
                .description("只展示选择结果，不执行交易或发送邮件")
                .left("打开玩家名单", this::players).build();
        ui.open(owner, viewer, ChestMenu.main(TITLE, refresh)
                .access(ApiMenus::allowed).button(22, select).build());
    }

    private void players(Player viewer) {
        ui.pick(owner, viewer, PlayerPicker.builder(this::main, this::main, (player, choice) -> {
            UiText.send(player, "选人", UiTone.SUCCESS, "已选择 " + choice.name()
                    + (choice.online() ? "（在线）" : "（离线）") + " · " + choice.id());
            main(player);
        }).title(PLAYERS).hint("查看玩家选择结果").access(ApiMenus::allowed).build());
    }
}
