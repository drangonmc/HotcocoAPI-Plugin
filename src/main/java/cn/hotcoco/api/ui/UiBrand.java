package cn.hotcoco.api.ui;

import cn.hotcoco.api.text.Gradient;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

/** 每个界面单独选择品牌。仅点缀窗口符号、说明符号及消息前缀，不覆盖按钮与风险色。 */
public enum UiBrand {
    API(0x38BDF8, 0x818CF8),
    MARKET(0xF59E0B, 0x34D399),
    ECONOMY(0xFDE047, 0x4ADE80),
    GUILD(0x2DD4BF, 0xFB923C);

    public final TextColor primary;
    public final TextColor secondary;
    private final Gradient gradient;

    UiBrand(int start, int end) {
        primary = TextColor.color(start);
        secondary = TextColor.color(end);
        gradient = Gradient.of(start, end);
    }

    public Component prefix(String feature) {
        return gradient.text("[" + feature + "]");
    }

    public Component title(String symbol, String name, String summary) {
        return ChestTitle.of(symbol, name, summary).color(primary);
    }

    /** 原版箱子标题底色较浅，名称与摘要仍使用深色，允许保留摘要中的局部强调。 */
    public Component title(String symbol, String name, Component summary) {
        return ChestTitle.of(symbol, name, summary).color(primary);
    }
}
