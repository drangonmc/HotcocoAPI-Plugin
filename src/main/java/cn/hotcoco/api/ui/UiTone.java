package cn.hotcoco.api.ui;

import net.kyori.adventure.text.format.TextColor;

/** 名称、说明、操作提示与聊天反馈共用同一组语义色。 */
public enum UiTone {
    INFO("✦", 0x38BDF8), SUCCESS("✓", 0x4ADE80), WARNING("⚠", 0xFDE047),
    DANGER("✕", 0xFB7185), MUTED("○", 0x64748B), ACTIVE("●", 0xFBBF24),
    ITEM("◆", 0xE879F9), PLAYER("●", 0x55FFFF), TRAVEL("⌂", 0x34D399), PAGE("▶", 0x55FF55);

    final String symbol;
    public final TextColor color;

    UiTone(String symbol, int rgb) {
        this.symbol = symbol;
        this.color = TextColor.color(rgb);
    }
}
