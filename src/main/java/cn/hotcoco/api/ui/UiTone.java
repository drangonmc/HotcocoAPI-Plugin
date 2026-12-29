package cn.hotcoco.api.ui;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;

/** 标题按按钮职责着色。保留旧常量，原有聊天状态色和按钮标题色可分别使用。 */
public enum UiTone {
    INFO("✦", 0x38BDF8), SUCCESS("✓", 0x4ADE80), WARNING("⚠", 0xFB923C),
    DANGER("✕", 0xFB7185), MUTED("○", 0x71717A), ACTIVE("●", 0xFBBF24),
    ITEM("◆", 0xF472B6), PLAYER("●", 0x67E8F9), TRAVEL("⌂", 0x34D399), PAGE("▶", 0x38BDF8),

    NAVIGATION("➜", 0x38BDF8), ACTION("✓", 0x34D399), WEALTH("¤", 0xFBBF24),
    SOCIAL("✦", 0xC084FC), QUALITY("◆", 0xF472B6), ARCHIVE("◇", 0xF4F4F5);

    final String symbol;
    public final TextColor color;

    UiTone(String symbol, int rgb) {
        this.symbol = symbol;
        this.color = TextColor.color(rgb);
    }

    /** 成功状态用翠绿，确认按钮用翡翠绿。普通警告用暖橙，警告按钮用珊瑚红。 */
    public TextColor titleColor() {
        return switch (this) {
            case INFO -> ARCHIVE.color;
            case SUCCESS -> ACTION.color;
            case WARNING -> DANGER.color;
            default -> color;
        };
    }

    /** 兼容旧版三参数入口。只认标准控件和完整名称，不按片段推断自定义商品的用途。 */
    static UiTone defaultTitle(Material material, String title) {
        return switch (title) {
            case "搜索", "排序", "筛选", "返回", "上一页", "下一页", "设置", "市场管理", "重载设置" -> NAVIGATION;
            case "上架物品", "领取箱", "创建商铺", "创建公会", "确认执行", "核对并上架", "恢复营业", "整份购买" -> ACTION;
            case "拍卖商品", "定价", "新单税率", "钱包统计", "累计营收", "我的竞拍", "限时拍卖", "参与竞拍",
                    "累计买入", "累计售出", "整份售价", "起拍总价", "调整总价", "精确输入售价", "精准加价" -> WEALTH;
            case "商铺招牌", "我的商铺", "合作邀请", "商铺街" -> SOCIAL;
            case "个人中心", "个人资料", "卖家信息" -> PLAYER;
            case "下架", "关店", "关闭商铺", "暂停营业", "暂停新交易", "异常核对", "管理下架" -> DANGER;
            case "交易记录", "市场指南", "常规说明", "历史记录" -> ARCHIVE;
            default -> switch (material) {
                case COMPARATOR, HOPPER, SPYGLASS -> NAVIGATION;
                case PLAYER_HEAD -> PLAYER;
                default -> ARCHIVE;
            };
        };
    }
}
