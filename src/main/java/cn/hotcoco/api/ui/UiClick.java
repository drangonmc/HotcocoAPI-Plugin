package cn.hotcoco.api.ui;

/** 仅这四种明确的操作可触发菜单功能。 */
public enum UiClick {
    LEFT("左键", 0x34D399, 0xA7F3D0),
    RIGHT("右键", 0x38BDF8, 0xBAE6FD),
    SHIFT_LEFT("Shift+左键", 0xFBBF24, 0xFDE68A),
    SHIFT_RIGHT("Shift+右键", 0xFB7185, 0xFECDD3);

    final String label;
    final int strip;
    final int ink;

    UiClick(String label, int strip, int ink) {
        this.label = label;
        this.strip = strip;
        this.ink = ink;
    }
}
