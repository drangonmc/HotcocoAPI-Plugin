package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import java.util.regex.Pattern;

/** 说明正文按数据类型着色。保持传入字符和空格原样，不把字符串当成格式标签。 */
public enum UiValue {
    MONEY(0xFDE047), POSITIVE(0x4ADE80), PLAYER(0x67E8F9),
    WARNING(0xFB923C), DANGER(0xFB7185), NORMAL(0xF4F4F5), DETAIL(0x71717A);

    private static final Pattern MEASURE = Pattern.compile(
            "([+−-]?[0-9][0-9,.]*)( *(?:/个|/件|/份|金币|银币|铜币|点券|元|%|％|件|个|人|份|格|条|次|点|笔|组|天|小时|分钟|秒|分) *)");

    public final TextColor color;

    UiValue(int rgb) { color = TextColor.color(rgb); }

    /** 自定义单位请传入完整后缀，例如 " 金币" 或 "%"。 */
    public Component text(String value, String suffix) {
        return Component.text(value, color).append(Component.text(suffix, DETAIL.color));
    }

    /** 只拆分完整的数量表达式。人名、任意句子和混合描述不会按局部数字重写。 */
    public Component text(String value) {
        if ((this == MONEY || this == NORMAL || this == WARNING || this == DANGER) && !value.isEmpty()
                && (Character.isDigit(value.charAt(0)) || "+-−".indexOf(value.charAt(0)) >= 0)) {
            var match = MEASURE.matcher(value);
            if (match.matches()) return text(match.group(1), match.group(2));
            var parts = Component.text();
            int start = 0;
            while (start < value.length() && match.region(start, value.length()).lookingAt()) {
                parts.append(text(match.group(1), match.group(2)));
                start = match.end();
            }
            if (start == value.length()) return parts.build();
        }
        return Component.text(value, color);
    }

    static boolean identifier(String value) {
        if (value.length() < 2 || value.charAt(0) != '#') return false;
        for (int i = 1; i < value.length(); i++) if (!Character.isDigit(value.charAt(i))) return false;
        return true;
    }

    /** 旧式纯文字字段只识别明确的标签和状态。新字段可以直接指定类型。 */
    static UiValue forField(String label, String value) {
        switch (label) {
            case "玩家", "玩家名", "卖家", "上架卖家", "买家", "收购人", "店主", "商家", "商家名", "领先者", "收件人" -> {
                return value.equals("暂无") ? DETAIL : PLAYER;
            }
            case "编号", "UUID", "订单号" -> { return DETAIL; }
        }
        if (value.equals("无") && label.endsWith("费用")) return POSITIVE;
        return switch (value) {
            case "免费", "充足", "在线", "当前在线", "已开启", "正常" -> POSITIVE;
            case "临期", "缺货", "即将到期", "不足" -> WARNING;
            case "已过期", "异常", "已关闭交易" -> DANGER;
            default -> switch (label) {
                case "价格", "售价", "出售价格", "单价", "总价", "费用", "本次费用", "预计费用", "税率",
                        "当前税率", "锁定税率", "成交税率", "税费", "余额", "金额", "收入", "营收", "出价", "当前出价", "成交金额",
                        "成交价", "上架费", "手续费", "佣金", "整份售价", "收购总价", "拍卖价", "当前价格", "创建费用", "修改费用", "扣款总额" -> MONEY;
                default -> identifier(value) ? DETAIL : NORMAL;
            };
        };
    }
}
