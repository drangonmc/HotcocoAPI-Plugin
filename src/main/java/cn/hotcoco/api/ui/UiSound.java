package cn.hotcoco.api.ui;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;

/** 原版短音。每次有效操作响一次，只发给操作本人。 */
public enum UiSound {
    CLICK("ui.button.click", .32f, 1.15f),
    PAGE("item.book.page_turn", .38f, 1.12f),
    BACK("ui.button.click", .32f, .85f),
    CHANGE("block.note_block.hat", .35f, 1.25f),
    SEARCH("item.spyglass.use", .32f, 1.3f),
    NOTICE("block.bell.use", .25f, 1.35f),
    CONFIRM("block.note_block.pling", .4f, 1.45f),
    CANCEL("block.note_block.bass", .32f, .85f),
    DENIED("block.note_block.bass", .26f, .65f),
    SILENT(null, 0, 0);

    private final Sound sound;
    UiSound(String name, float volume, float pitch) {
        sound = name == null ? null : Sound.sound(Key.key("minecraft", name), Sound.Source.MASTER, volume, pitch);
    }

    public void play(Audience player) {
        if (sound != null) player.playSound(sound);
    }
}
