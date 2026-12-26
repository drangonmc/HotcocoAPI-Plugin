package cn.hotcoco.probe;

import cn.hotcoco.api.text.Gradient;
import cn.hotcoco.api.ui.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.stream.IntStream;

import static cn.hotcoco.api.ui.UiClick.*;
import static cn.hotcoco.api.ui.UiTone.*;

/** SDK 独立用例。每次打开创建一份状态，所有变更都只回显，不修改真实资产。 */
final class MenuDemo {
    private final Plugin owner;
    private final HotcocoUi ui;
    private int sort;
    private boolean descending = true;
    private boolean enabled = true;
    private boolean filtered;
    private String keyword = "";
    private int radius = 20;

    MenuDemo(Plugin owner, HotcocoUi ui) {
        this.owner = owner;
        this.ui = ui;
    }

    void main(Player viewer) {
        var main = ChestMenu.main(Gradient.BRAND.text("可可商铺 · 展示"),
                UiButton.of(Material.BOOK, "✦", "商铺目录").description("查看商铺的全部商品")
                        .left("进入商品列表", this::market).build());
        main.notification(UiControls.bell("有 1 条新提醒", p -> UiText.send(p, "商铺", INFO, "欢迎使用演示商铺")));
        main.button(10, UiButton.of(Material.OAK_DOOR, "⌂", "公会驻地", TRAVEL)
                .field("驻地系统等级", "0 / 6").description("选择并传送至已绑定的公会驻地")
                .left("点击进入驻地列表", this::destinations).build());
        main.button(11, UiButton.of(Material.WRITABLE_BOOK, "✉", "选择收件人")
                .left("从本服记录选择玩家", this::players).build());
        main.button(12, UiButton.of(Material.CHEST, "◆", "浏览商品")
                .left("查看待售物品", this::market).build());
        main.button(13, UiControls.toggle(Material.NOTE_BLOCK, "提及提醒", "被提及时播放提醒", enabled,
                "清脆叮咚", p -> { enabled = !enabled; main(p); }, UiSound.NOTICE::play));
        main.button(14, UiControls.stepper(Material.GRASS_BLOCK, "领地扩张半径", radius, 5, 50, "格",
                (radius * 25) + " 金币", (p, value) -> { radius = value; main(p); }));
        main.button(15, UiControls.member(new PlayerChoice(viewer.getUniqueId(), viewer.getName(), true), "副会长", "主世界")
                .field("本周贡献", "1,280 点").left("发起私聊", p -> UiText.send(p, "成员", INFO, "仅作私聊演示"))
                .right("查看成员职位", p -> UiText.send(p, "成员", INFO, "副会长"))
                .on(SHIFT_RIGHT, "移出公会前确认", UiSound.CLICK, p -> confirm(p, "移出成员", this::main)).build());
        main.button(16, UiControls.danger(Material.TNT, "解散公会", "解散后不能撤销", "",
                p -> confirm(p, "解散公会", this::main)));
        main.button(22, UiControls.danger(Material.BARRIER, "清理缓存", "管理员可用", "冷却中", this::main));
        main.button(31, UiButton.of(Material.PLAYER_HEAD,"●","自定义名单")
                .left("查看指定的两位候选人", p -> ui.pick(owner, p, PlayerPicker.builder(this::main, this::main,
                        (who, picked) -> UiText.send(who, "选择", SUCCESS, picked.name()))
                        .candidates(List.of(new PlayerChoice(p.getUniqueId(),p.getName()),
                                new PlayerChoice(new java.util.UUID(0, 4), "OfflineShop"))).build())).build());
        main.button(32, UiButton.of(Material.SHIELD, "◆", "公会列表")
                .left("浏览公会", this::guilds).build());
        ui.open(owner, viewer, main.build());
    }

    private void market(Player viewer) {
        var menu = ChestMenu.child(Gradient.BRAND.text("商品列表"), this::main, this::main);
        int total = filtered ? 28 : 57;
        var entries = IntStream.rangeClosed(1, total).mapToObj(n -> "商品 " + n)
                .filter(label -> label.contains(keyword)).collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        if (sort == 1) entries.sort(String::compareTo);
        if (!descending) java.util.Collections.reverse(entries);
        menu.button(2, UiControls.category(Material.GOLDEN_APPLE, "全部商品", "浏览当前分类", total, true, this::market, this::market));
        menu.button(4, UiControls.search("搜索商品", keyword, entries.size(),
                p -> ui.search(owner, p, "搜索商品", keyword, (who, text) -> { keyword = text; market(who); }, this::market),
                p -> { keyword = ""; market(p); }));
        menu.button(47, UiControls.sort(List.of("上架时间", "商品名称"), sort, descending,
                p -> { sort = 1 - sort; market(p); }, p -> { descending = !descending; market(p); },
                p -> { sort = 0; descending = true; market(p); }));
        menu.button(51, UiControls.filter(filtered ? "在售" : "", entries.size(),
                p -> { filtered = !filtered; market(p); }, p -> { filtered = false; market(p); }));
        menu.items(entries.size(), i -> UiControls.product(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 8),
                        entries.get(i), 8, "2,400 金币", "300/个", "DragonHua", "11 小时 24 分")
                .left("查看购买确认", p -> confirm(p, "购买" + entries.get(i), this::market))
                .right("查看物品属性", p -> UiText.send(p, "商铺", INFO, "附魔金苹果 ×8"))
                .on(SHIFT_LEFT, "加入关注收藏", UiSound.CHANGE, p -> UiText.send(p, "商铺", SUCCESS, "已演示收藏")).build());
        ui.open(owner, viewer, menu.build());
    }

    private void guilds(Player viewer) {
        var menu = ChestMenu.child(Gradient.BRAND.text("公会列表"), this::main, this::main)
                .leadingAction(UiButton.of(Material.WRITABLE_BOOK,"✎","创建公会")
                        .left("查看创建要求并确认", p -> confirm(p,"创建公会",this::guilds)).build())
                .items(28, i -> UiButton.of(Material.SHIELD,"◆","公会 " + (i+1))
                        .left("查看公会资料", p -> UiText.send(p,"公会",INFO,"公会 " + (i+1))).build());
        ui.open(owner,viewer,menu.build());
    }

    private void destinations(Player viewer) {
        var entry = UiControls.destination(Material.COMPASS, "樱花山庄", "主世界", "X 248  Y 71  Z -912", "仅信任成员", false)
                .left("传送至此位置", p -> UiText.send(p, "驻地", INFO, "仅作传送演示"))
                .right("切换访问权限", p -> UiText.send(p, "驻地", INFO, "仅作权限演示"))
                .on(SHIFT_RIGHT, "删除传送点前确认", UiSound.CLICK, p -> confirm(p, "删除传送点", this::destinations)).build();
        ui.open(owner, viewer, ChestMenu.child(Gradient.BRAND.text("驻地列表"), this::main, this::main).button(10,entry).build());
    }

    private void players(Player viewer) {
        ui.pick(owner, viewer, PlayerPicker.builder(this::main, this::main, (p, choice) ->
                UiText.send(p, "邮箱", SUCCESS, "示例收件人 " + choice.name())).hint("选为收件人").build());
    }

    private void confirm(Player viewer, String action, java.util.function.Consumer<Player> previous) {
        var subject = UiButton.of(action.startsWith("购买") ? Material.ENCHANTED_GOLDEN_APPLE : Material.SHIELD,
                        "◆", action, WARNING)
                .field("本次费用", action.startsWith("购买") ? "2,400 金币" : "无")
                .description("演示操作，不会扣款或更改数据").build();
        ui.confirm(owner, viewer, new Confirmation(Gradient.BRAND.text("确认操作"), subject, previous, this::main,
                p -> p.hasPermission("hotcocoprobe.console"), p -> {
                    owner.getLogger().info("UI CONFIRMED " + action);
                    UiText.send(p, "确认", SUCCESS, "演示完成 " + action);
                }, previous));
    }
}
