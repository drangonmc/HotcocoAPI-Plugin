package cn.hotcoco.probe;

import net.kyori.adventure.text.Component;
import cn.hotcoco.api.ui.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.math.BigDecimal;
import java.time.Duration;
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
    private AmountRow price = AmountRow.of("总价", "金币", new BigDecimal("250.00"),
            new BigDecimal("0.01"), new BigDecimal("500.00"))
            .steps(new BigDecimal("0.01"), BigDecimal.ONE, BigDecimal.TEN);
    private AmountRow count = AmountRow.of("数量", "个", 1, 1, 64);

    MenuDemo(Plugin owner, HotcocoUi ui) {
        this.owner = owner;
        this.ui = ui;
    }

    void main(Player viewer) {
        var main = ChestMenu.main(UiBrand.MARKET.title("⌂", "可可商铺", "演示"),
                GuideBook.builder("商铺说明", "操作技巧", "浏览示例商品，查看商铺规则").brand(UiBrand.MARKET)
                        .field("商品列表", "点击箱子进入")
                        .field("收件人", UiValue.NORMAL, "通过望远镜查找玩家")
                        .warning("示例不会实际扣款或发货")
                        .command("/hotcoco demo help")
                        .help("demo", "在聊天栏查看交互帮助").build());
        main.notification(UiControls.bell("有 1 条新提醒", p -> UiText.send(p, "商铺", INFO, "欢迎使用演示商铺")));
        main.button(10, UiButton.of(Material.OAK_DOOR, "⌂", "公会驻地", TRAVEL)
                .field("驻地系统等级", "0 / 6").description("选择并传送至已绑定的公会驻地")
                .left("点击进入驻地列表", this::destinations).build());
        main.button(11, UiButton.of(Material.WRITABLE_BOOK, "✉", "选择收件人", ACTION)
                .left("从本服记录选择玩家", this::players).build());
        main.button(12, UiButton.of(Material.CHEST, "◆", "浏览商品", ARCHIVE)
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
        main.button(32, UiButton.of(Material.SHIELD, "◆", "公会列表", SOCIAL)
                .left("浏览公会", this::guilds).build());
        main.button(19, UiButton.of(Material.PAPER, "✦", "上架说明").left("查看上架示例", this::sell).build());
        main.button(20, UiButton.of(Material.OAK_SIGN, "⌂", "商铺街", SOCIAL).left("查看商铺示例", this::shops).build());
        main.button(21, UiButton.of(Material.REPEATER, "⚙", "经营规则", NAVIGATION).left("查看管理示例", this::rules).build());
        main.button(23, UiButton.of(Material.GOLD_INGOT, "¤", "价格与数量", WEALTH)
                .left("调整价格和数量", this::amounts).build());
        main.button(25, UiButton.of(Material.PAINTING, "✦", "配色示例", ARCHIVE)
                .left("查看七类按钮和数据颜色", this::palette).build());
        ui.open(owner, viewer, main.build());
    }

    /** 本页只用示例数据。按钮的颜色说明职责，品牌色只点缀说明和消息。 */
    private void palette(Player viewer) {
        var brand = UiBrand.MARKET;
        var tips = GuideBook.builder("市场指南", "演示", "悬停比较各类标题与数值")
                .brand(brand).field("示例编号", "#1042").field("展示费用", UiValue.POSITIVE, "免费").build();
        var preview = ChestMenu.child(brand.title("✦", "配色示例", "玩家市场"), this::main, this::main)
                .guide(tips)
                .button(10, UiButton.of(Material.SPYGLASS, "⌕", "搜索商品", NAVIGATION)
                        .left("打开商品列表并使用望远镜搜索", this::market).build())
                .button(11, UiButton.of(Material.CHEST, "↓", "领取箱", ACTION)
                        .field("待领取", "8 件").field("背包空间", "充足")
                        .left("查看领取提示", p -> UiText.send(p, brand, "市场", SUCCESS, "演示物品可领取")).build())
                .button(12, UiButton.of(Material.GOLD_INGOT, "¤", "限时拍卖", WEALTH)
                        .field("当前出价", UiValue.MONEY, "250.00 金币").field("税率", "5%")
                        .field("卖家", UiValue.PLAYER, "DragonHua").field("编号", "#1042")
                        .left("查看价格和数量", this::amounts).build())
                .button(13, UiButton.of(Material.OAK_SIGN, "⌂", "我的商铺", SOCIAL)
                        .field("合作邀请", "2 份").left("进入商铺街", this::shops).build())
                .button(14, UiControls.member(new PlayerChoice(viewer.getUniqueId(), viewer.getName(), true), "店主", "")
                        .left("查看玩家名单", this::players).build())
                .button(15, UiButton.of(Material.BOOK, "◇", "交易记录", ARCHIVE)
                        .field("成交时间", "12:30").field("手续费", "免费").field("编号", "#1042").build())
                .button(16, UiControls.danger(Material.BARRIER, "关闭商铺", "操作不可撤销", "", p -> confirm(p, "关闭商铺", this::palette)))
                .button(20, UiButton.of(Material.ENCHANTED_BOOK, "◆", "史诗藏品", QUALITY)
                        .field("库存", "缺货").build())
                .button(21, listing("拍卖中", Duration.ofMinutes(30)))
                .button(22, listing("即将到期", Duration.ofMinutes(29)))
                .build();
        ui.open(owner, viewer, preview);
    }

    private UiButton listing(String label, Duration timeLeft) {
        return UiControls.product(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 8), label, 8,
                "2,400 金币", "300/个", "DragonHua", timeLeft.toMinutes() + " 分钟", WEALTH, timeLeft)
                .left("查看商品列表", this::market).build();
    }

    private void amounts(Player viewer) {
        var title = UiBrand.ECONOMY.title("¤", "调节示例", Component.text("起始价 ")
                .append(Component.text(price.formatted(), ChestTitle.GOLD)));
        var tips = GuideBook.builder("调节说明", "草稿", "左红减，右绿加，中间切换倍率")
                .brand(UiBrand.ECONOMY).field("金额精度", UiValue.MONEY, "0.01 金币").warning("仅调整草稿，不会扣款").build();
        var overview = UiControls.member(new PlayerChoice(viewer.getUniqueId(), viewer.getName(), true),
                "当前玩家", "").left("查看当前草稿", p ->
                UiText.send(p, "草稿", INFO, price.formatted() + " · " + count.formatted())).build();
        var menu = ChestMenu.child(title, this::main, this::main)
                .guide(tips).button(4, overview)
                .amountRow(3, price, (p, next) -> price = next)
                .amountRow(4, count, (p, next) -> count = next)
                .button(40, UiButton.of(Material.PAPER, "✓", "查看草稿")
                        .left("查看当前金额和数量", p -> UiText.send(p, "草稿", SUCCESS,
                                price.formatted() + " · " + count.formatted())).build());
        ui.open(owner, viewer, menu.build());
    }

    private void market(Player viewer) {
        int total = filtered ? 28 : 142;
        var entries = IntStream.rangeClosed(1, total).mapToObj(n -> "商品 " + n)
                .filter(label -> label.contains(keyword)).collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        var menu = ChestMenu.child(UiBrand.MARKET.title("✦", "玩家市场", entries.size() + " 件在售"), this::main, this::main)
                .guide(GuideBook.builder("逛市场小贴士", "操作技巧", "左键查看购买确认，右键查看商品详情")
                        .brand(UiBrand.MARKET).field("快速翻页", Component.text("Shift+左键", UiText.VALUE), "直达首页或末页")
                        .field("一键清空", "右键望远镜清搜索，右键漏斗清筛选")
                        .field("收货方式", Component.text("成交商品统一进领取箱，绝不掉地", SUCCESS.color))
                        .command("/hotcoco market").build());
        if (sort == 1) entries.sort(String::compareTo);
        if (!descending) java.util.Collections.reverse(entries);
        menu.button(2, UiControls.category(Material.GOLDEN_APPLE, "全部商品", "浏览当前分类", total, true, this::market, this::market));
        menu.button(47, UiControls.search("搜索商品", keyword, entries.size(),
                p -> ui.search(owner, p, "搜索商品", keyword, (who, text) -> { keyword = text; market(who); }, this::market),
                p -> { keyword = ""; market(p); }));
        menu.button(4, UiControls.sort(List.of("上架时间", "商品名称"), sort, descending,
                p -> { sort = 1 - sort; market(p); }, p -> { descending = !descending; market(p); },
                p -> { sort = 0; descending = true; market(p); }));
        menu.button(51, UiControls.filter(filtered ? "在售" : "", entries.size(),
                p -> { filtered = !filtered; market(p); }, p -> { filtered = false; market(p); }));
        menu.items(entries.size(), i -> UiControls.product(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 8),
                        entries.get(i), 8, "2,400 金币", "300/个", "DragonHua", "11 小时 24 分")
                .left("查看购买确认", p -> confirm(p, "购买" + entries.get(i), this::market))
                .right("查看物品属性", p -> detail(p, entries.get(i)))
                .on(SHIFT_LEFT, "加入关注收藏", UiSound.CHANGE, p -> UiText.send(p, "商铺", SUCCESS, "已演示收藏")).build());
        ui.open(owner, viewer, menu.build());
    }

    // 以下金额和规则只用于说明卡排版，不读取或修改真实市场数据。
    private void sell(Player viewer) {
        var book = GuideBook.builder("上架说明", "功能贴士", "将主手整叠或部分物品寄售到全服市场")
                .field("当前税率", UiValue.MONEY.text("5%"), "上架时锁定，成交扣除")
                .field("在售上限", UiValue.NORMAL.text("20 份"), "一口价保留 7 天")
                .field("快捷调数", Component.text("Shift+左/右键 ±10", UiText.VALUE))
                .warning("拍卖有人出价后不可改价或撤回")
                .command("/hotcoco market sell").build();
        ui.open(owner, viewer, ChestMenu.child(ChestTitle.of("✦", "上架", "一口价"), this::main, this::main)
                .guide(book).build());
    }

    private void shops(Player viewer) {
        var book = GuideBook.builder("商铺说明", "合伙规则", "多名玩家共用店铺货架与招牌，账务各自独立")
                .field("合伙名额", Component.text("最多 ", UiText.VALUE).append(UiValue.NORMAL.text("5 人")), "待接受邀请也占席")
                .field("收款归属", Component.text("谁上架谁收款", SUCCESS.color), "店主不抽成")
                .field("修改费用", Component.text("改名 ", UiText.VALUE).append(UiValue.MONEY.text("5 金币"))
                        .append(Component.text("  ·  简介或招牌", UiText.LABEL)).append(UiValue.POSITIVE.text("免费")))
                .warning("关店或离店后在售商品转为个人寄售")
                .command("/hotcoco market shop").build();
        var close = UiControls.danger(Material.BARRIER, "关闭商铺", "此操作不可撤销", "", p ->
                ui.confirm(owner, p, new Confirmation(ChestTitle.of("⚠", "确认关闭商铺", "不可撤销", ChestTitle.RED),
                        UiButton.of(Material.OAK_SIGN, "⌂", "关闭商铺", DANGER)
                                .description("仅演示，不会关闭实际商铺").build(),
                        this::shops, this::main, who -> who.hasPermission("hotcocoprobe.console"),
                        who -> UiText.send(who, "商铺", INFO, "演示已确认"), this::shops)));
        ui.open(owner, viewer, ChestMenu.child(ChestTitle.of("⌂", "商铺街", "暂无店铺", ChestTitle.TEAL),
                this::main, this::main).guide(book).button(22, close).build());
    }

    private void rules(Player viewer) {
        var book = GuideBook.builder("规则修改说明", "管理员必读", "调整税率与交易限额，重启后仍然保留")
                .field("生效范围", Component.text("仅作用于新上架与新开店操作", WARNING.color))
                .field("安全备份", Component.text("自动备份 config.before-menu.yml", SUCCESS.color))
                .field("异常核对", Component.text("/hotcoco market audit", DANGER.color))
                .warning("禁止在运行中更改币种或小数位数")
                .command("/hotcoco market help category 管理").build();
        ui.open(owner, viewer, ChestMenu.child(ChestTitle.of("⚙", "经营规则", "管理员"), this::main, this::main)
                .access(p -> p.hasPermission("hotcocoprobe.console")).guide(book).build());
    }

    private void detail(Player viewer, String label) {
        int number = 1041 + Integer.parseInt(label.substring(3));
        var title = ChestTitle.of("◆", "商品详情", "#" + number + " · 限时拍卖", ChestTitle.ORANGE);
        ui.open(owner, viewer, ChestMenu.child(title, this::market, this::main)
                .button(22, UiButton.of(Material.ENCHANTED_GOLDEN_APPLE, "◆", label, QUALITY)
                        .description("附魔金苹果 ×8").build()).build());
    }

    private void guilds(Player viewer) {
        var menu = ChestMenu.child(UiBrand.GUILD.title("◆", "公会列表", "共 28 个"), this::main, this::main)
                .leadingAction(UiButton.of(Material.WRITABLE_BOOK,"✎","创建公会",ACTION)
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
        ui.open(owner, viewer, ChestMenu.child(ChestTitle.of("⌂", "驻地列表", "主世界", ChestTitle.TEAL),
                this::main, this::main).button(10,entry).build());
    }

    private void players(Player viewer) {
        ui.pick(owner, viewer, PlayerPicker.builder(this::main, this::main, (p, choice) ->
                UiText.send(p, "邮箱", SUCCESS, "示例收件人 " + choice.name())).hint("选为收件人").build());
    }

    private void confirm(Player viewer, String action, java.util.function.Consumer<Player> previous) {
        var subject = UiButton.of(action.startsWith("购买") ? Material.ENCHANTED_GOLDEN_APPLE : Material.SHIELD,
                        "◆", action, action.startsWith("购买") ? WEALTH : action.startsWith("创建") ? ACTION : DANGER)
                .field("本次费用", action.startsWith("购买") ? "2,400 金币" : "无")
                .description("演示操作，不会扣款或更改数据").build();
        ui.confirm(owner, viewer, new Confirmation(ChestTitle.of("⚠", "确认操作", action, ChestTitle.RED),
                subject, previous, this::main,
                p -> p.hasPermission("hotcocoprobe.console"), p -> {
                    owner.getLogger().info("UI CONFIRMED " + action);
                    UiText.send(p, "确认", SUCCESS, "演示完成 " + action);
                }, previous));
    }
}
