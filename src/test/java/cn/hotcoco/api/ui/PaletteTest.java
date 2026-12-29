package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static cn.hotcoco.api.ui.StyleTest.plain;
import static org.junit.jupiter.api.Assertions.*;

class PaletteTest {
    private static int rgb(Component text) {
        return text.color().value();
    }

    @Test void neutralBaseAndReservedNavigationHaveDistinctTitles() {
        assertEquals(0xA1A1AA, UiText.NOTE.value());
        assertEquals(0x71717A, UiText.LABEL.value());
        assertEquals(0xF4F4F5, UiText.VALUE.value());
        assertEquals(0xF4F4F5, rgb(UiButton.of(Material.PAPER, "✦", "交易记录").build().name()));
        assertEquals(0xF4F4F5, rgb(UiButton.of(Material.PAPER, "✦", "自定义栏目").build().name()));
        var guide = GuideBook.builder("逛市场小贴士", "操作技巧", "说明").build();
        var sort = UiControls.sort(List.of("价格"), 0, false, p -> {}, p -> {}, null).withGuide(guide);
        assertEquals(0x38BDF8, rgb(sort.name()));
        assertEquals(0xF4F4F5, rgb(guide.name()));
        assertTrue(sort.lore().contains(guide.name()));
        assertEquals(0x38BDF8, rgb(UiControls.search("查找", "", 0, p -> {}, p -> {}).name()));
        assertEquals(0x38BDF8, rgb(UiText.title("▶", "下一页", UiTone.PAGE)));
        assertEquals(0x38BDF8, rgb(ChestMenu.main(Component.text("主界面")).build().fixed().get(49).name()));
        assertEquals(0x34D399, rgb(UiButton.of(Material.CHEST, "✓", "领取箱").build().name()));
        assertEquals(0x34D399, rgb(UiButton.of(Material.LIME_DYE, "✓", "确认", UiTone.SUCCESS).build().name()));
        assertEquals(0x67E8F9, rgb(UiButton.player(new PlayerChoice(UUID.randomUUID(), "Cocoa", false)).build().name().children().getFirst()));
        assertEquals(0xFB7185, rgb(UiControls.danger(Material.BARRIER, "关店", "不可撤销", "", p -> {}).name()));
    }

    @Test void matchingIsExactAndExplicitRolesTakePrecedence() {
        assertEquals(0xF4F4F5, rgb(UiButton.of(Material.PAPER, "◆", "异常核对说明").build().name()));
        assertEquals(0xC084FC, rgb(UiButton.of(Material.PAPER, "◆", "我的商铺").build().name()));
        assertEquals(0xFBBF24, rgb(UiButton.of(Material.PAPER, "◆", "新单税率").build().name()));
        assertEquals(0xFB7185, rgb(UiButton.of(Material.PAPER, "◆", "异常核对").build().name()));
        assertEquals(0xF472B6, rgb(UiButton.of(Material.HOPPER, "◆", "我的商铺", UiTone.QUALITY).build().name()));
        assertEquals(0xF4F4F5, rgb(GuideBook.builder("领取箱", "说明", "说明正文").build().name()));
    }

    private static int colorOf(Component line, String token) {
        if (((TextComponent) line).content().equals(token)) return rgb(line);
        for (Component child : line.children()) {
            int color = colorOf(child, token);
            if (color != -1) return color;
        }
        return -1;
    }

    @Test void ordinaryStringFieldsUseTheSameRulesAsGuideBooks() {
        var button = UiButton.of(Material.PAPER, "✦", "明细").field("税率", "5%")
                .field("出售价格", "2,400.00 金币").field("卖家", "Cocoa").field("费用", "免费")
                .field("编号", "#1042").field("库存", "缺货").field("剩余时间", "11 小时 24 分").build();
        var lore = button.lore();
        assertEquals(0xFDE047, colorOf(lore.get(0), "5"));
        assertEquals(0x71717A, colorOf(lore.get(0), "%"));
        assertEquals(0xFDE047, colorOf(lore.get(1), "2,400.00"));
        assertEquals(0x71717A, colorOf(lore.get(1), " 金币"));
        assertEquals(0x67E8F9, colorOf(lore.get(2), "Cocoa"));
        assertEquals(0x4ADE80, colorOf(lore.get(3), "免费"));
        assertEquals(0x71717A, colorOf(lore.get(4), "#1042"));
        assertEquals(0xFB923C, colorOf(lore.get(5), "缺货"));
        assertEquals("剩余时间  11 小时 24 分", plain(lore.get(6)));
        assertEquals(0xF4F4F5, colorOf(lore.get(6), "24"));
        assertEquals(0x71717A, colorOf(lore.get(6), " 小时 "));
        var book = GuideBook.builder("价格", "说明", "真实费用").field("税率", "5%").build();
        assertTrue(book.lore().contains(lore.getFirst()));
        assertEquals(0xF4F4F5, colorOf(UiText.field("坐标", "X 248 Y 71"), "X 248 Y 71"));
        assertEquals(0x67E8F9, colorOf(UiText.field("卖家", "免费"), "免费"));
    }

    @Test void mixExplicitDataTypesWithoutRewritingUserText() {
        var custom = Component.text("自选", net.kyori.adventure.text.format.TextColor.color(0xAABBCC));
        var lines = UiButton.of(Material.GOLD_INGOT, "¤", "最新出价", UiTone.WEALTH)
                .field("展示", UiValue.MONEY.text("250.00", " 可可豆"))
                .field("昵称", UiValue.PLAYER, "<red>123</red>")
                .field("读取", custom).build().lore();
        assertEquals("展示  250.00 可可豆", plain(lines.getFirst()));
        assertEquals(0x71717A, colorOf(lines.getFirst(), " 可可豆"));
        assertEquals(0x67E8F9, colorOf(lines.get(1), "<red>123</red>"));
        assertEquals(0xAABBCC, colorOf(lines.get(2), "自选"));
        assertEquals(0xF4F4F5, rgb(UiValue.NORMAL.text("2 件可领取")));
        assertEquals(0xFB7185, rgb(UiValue.DANGER.text("已过期")));
        assertEquals(UiTone.DANGER.color, UiTone.WARNING.titleColor());
        assertEquals(0xFB923C, rgb(UiValue.WARNING.text("缺货")));
    }

    @Test void brandAccentsNeverRepaintTheNameOrRiskAndDoNotLeakToAnotherMenu() {
        var colors = new int[][] {{0x38BDF8,0x818CF8}, {0xF59E0B,0x34D399},
                {0xFDE047,0x4ADE80}, {0x2DD4BF,0xFB923C}};
        int n = 0;
        for (var brand : List.of(UiBrand.API, UiBrand.MARKET, UiBrand.ECONOMY, UiBrand.GUILD)) {
            var menu = ChestMenu.main(brand.title("◆","登记", Component.text("告警",ChestTitle.RED))).build();
            assertEquals(colors[n][0], rgb(menu.title()));
            assertEquals(ChestTitle.INK, menu.title().children().getFirst().color());
            assertEquals(ChestTitle.RED, menu.title().children().get(2).color());
            var prefix = UiText.message(brand, "通知", UiTone.SUCCESS, "完成").children().getFirst();
            assertEquals(colors[n][0], rgb(prefix.children().getFirst()));
            assertEquals(colors[n][1], rgb(prefix.children().getLast()));
            n++;
        }
        var ordinary = GuideBook.builder("交易记录", "历史", "说明").build();
        var branded = GuideBook.builder("交易记录", "历史", "说明").brand(UiBrand.MARKET).build();
        assertEquals(plain(ordinary.name()), plain(branded.name()));
        assertEquals(0xF59E0B, colorOf(branded.name(), "✦ "));
        assertEquals(0xF4F4F5, colorOf(branded.name(), "交易记录"));
        assertEquals(0xF4F4F5, rgb(ordinary.name()));
        assertEquals(UiText.message("通知",UiTone.INFO, "完成"), UiText.message(UiBrand.API,"通知",UiTone.INFO,"完成"));
    }

    @Test void currencyAndQuantityKeepTheirTypeAfterChangingAmountOrFactor() {
        var cash = AmountRow.of("报价","可可豆",10,1,300).asMoney().multipliers(1,5).press(0).press(1);
        assertTrue(cash.isMoney());
        assertEquals("15 可可豆", cash.formatted());
        assertTrue(AmountRow.of("总价","金币",1,1,2).isMoney());
        assertFalse(AmountRow.of("数量","件",1,1,2).press(1).isMoney());
        assertEquals(0x71717A, colorOf(UiValue.MONEY.text("300/个"), "/个"));
    }

    @Test void aLegacyInfoListingIsNeutralAndCommandsOutrankIcons() {
        var listing = UiText.title("#1042", "一口价出售 · 钻石", UiTone.INFO);
        assertEquals("#1042 一口价出售 · 钻石", plain(listing));
        assertEquals(0x71717A, colorOf(listing, "#1042 "));
        assertEquals(0xF4F4F5, colorOf(listing, "一口价出售 · 钻石"));
        assertEquals(0xF4F4F5, rgb(UiText.title("◆","资料",UiTone.INFO)));
        assertEquals(0x38BDF8, UiTone.INFO.color.value());
        assertEquals(0xFB7185, rgb(UiButton.of(Material.SPYGLASS,"☒","管理下架").build().name()));
        assertEquals(0x38BDF8, rgb(UiButton.of(Material.SPYGLASS,"⌕","搜索材料").build().name()));
        assertEquals(0xFBBF24, rgb(UiButton.of(Material.GOLD_INGOT,"¤","新单税率").build().name()));
        var tax = UiButton.of(Material.GOLD_INGOT,"%","新单税率").field("当前","5%").build();
        assertEquals(0xFDE047, colorOf(tax.lore().getFirst(), "5"));
        var progress = UiButton.of(Material.BOOK,"◆","进度").field("当前","5%").build();
        assertEquals(0xF4F4F5, colorOf(progress.lore().getFirst(), "5"));
    }

    @Test void timeWarningStartsStrictlyBelowThirtyMinutes() {
        assertFalse(UiControls.expiring(java.time.Duration.ofMinutes(30)));
        assertTrue(UiControls.expiring(java.time.Duration.ofSeconds(1799)));
        assertTrue(UiControls.expiring(java.time.Duration.ZERO));
        assertTrue(UiControls.expiring(java.time.Duration.ofSeconds(-1)));
    }
}
