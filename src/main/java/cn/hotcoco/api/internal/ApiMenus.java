package cn.hotcoco.api.internal;

import cn.hotcoco.api.ui.*;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** 管理员入口只查询状态和演示选人，不直接修改任何业务数据。 */
final class ApiMenus {
    private static final Component TITLE = ChestTitle.of("✦", "HotcocoAPI", "管理面板");
    private static final Component PLAYERS = ChestTitle.of("●", "选择玩家", "在线优先", ChestTitle.TEAL);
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
        var book = GuideBook.builder("数据库状态", "管理员必读", "查看连接情况，右键发起后台检查")
                .field("默认数据库", Component.text(defaultSql, UiTone.SUCCESS.color));
        for (String status : hub.status()) {
            int split = status.indexOf(" · ");
            if (split > 0) book.field(status.substring(0, split), status.substring(split + 3));
        }
        return book.command("/hotcoco api status")
                .help("api", "在聊天栏查看管理帮助")
                .right("重新检查并刷新状态", this::refresh).build();
    }

    private void refresh(Player player) {
        var current = player.getOpenInventory().getTopInventory();
        hub.check(owner.getLogger());
        int guideSlot = ChestLayout.STANDARD.guide();
        current.setItem(guideSlot, statusBook().display());
        // 只更新仍在看的这本书，不重开窗口，也不在关闭菜单后抢回玩家视图。
        player.getScheduler().runDelayed(owner, task -> {
            if (allowed(player) && player.getOpenInventory().getTopInventory().getHolder(false) == current.getHolder(false)) {
                current.setItem(guideSlot, statusBook().display());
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
