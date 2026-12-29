package cn.hotcoco.api.internal;

import cn.hotcoco.api.ui.*;
import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.math.BigDecimal;

/** 管理员入口只查询状态、演示选人和调节草稿，不直接修改任何业务数据。 */
final class ApiMenus {
    private static final Component TITLE = UiBrand.API.title("✦", "HotcocoAPI", "管理面板");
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
                .skin(viewer.getUniqueId())
                .description("按名字查找本服在线和离线玩家")
                .description("只展示选择结果，不执行交易或发送邮件")
                .left("打开玩家名单", this::players).build();
        var amount = UiButton.of(Material.GOLD_INGOT, "¤", "调节条试用", UiTone.WEALTH)
                .description("只调整示例金额和数量，不读取余额或扣款")
                .left("试用加减按钮", this::amounts).build();
        ui.open(owner, viewer, ChestMenu.main(TITLE, refresh)
                .access(ApiMenus::allowed).button(22, select).button(24, amount).build());
    }

    private void amounts(Player viewer) {
        var money = AmountRow.of("金额", "金币", new BigDecimal("250.00"),
                new BigDecimal("0.01"), new BigDecimal("500.00"))
                .steps(new BigDecimal("0.01"), BigDecimal.ONE, BigDecimal.TEN);
        var quantity = AmountRow.of("数量", "件", 1, 1, 64);
        Component status = Component.text("起始 ").append(Component.text(money.formatted(), ChestTitle.GOLD));
        var tips = GuideBook.builder("调节示范", "仅供试用", "左侧红色减少，右侧绿色增加")
                .field("中央按钮", "依次切换 1、10、100 倍")
                .field("当前数值", "以每一行的中央物品为准")
                .warning("不影响真实余额或物品，关闭后重置").build();
        var menu = ChestMenu.child(UiBrand.API.title("¤", "调节示范", status), this::main, this::main)
                .access(ApiMenus::allowed).guide(tips)
                .amountRow(3, money, this::showDraft)
                .amountRow(4, quantity, this::showDraft).build();
        ui.open(owner, viewer, menu);
    }

    private void showDraft(Player player, AmountRow row) {
        net.kyori.adventure.audience.Audience viewer = player;
        viewer.sendActionBar(Component.text(row.label() + "  " + row.formatted() + "    ×" + row.factor(), row.isMoney() ? UiValue.MONEY.color : UiValue.NORMAL.color));
    }

    private void players(Player viewer) {
        ui.pick(owner, viewer, PlayerPicker.builder(this::main, this::main, (player, choice) -> {
            UiText.send(player, "选人", UiTone.SUCCESS, "已选择 " + choice.name()
                    + (choice.online() ? "（在线）" : "（离线）") + " · " + choice.id());
            main(player);
        }).title(PLAYERS).hint("查看玩家选择结果")
                .guide(GuideBook.builder("选人示范", "在线优先", "输入玩家名或 UUID，点击头像查看结果")
                        .field("选择结果", "仅回显姓名和编号，不发送邮件").build())
                .access(ApiMenus::allowed).build());
    }
}
