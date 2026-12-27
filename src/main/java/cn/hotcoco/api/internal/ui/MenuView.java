package cn.hotcoco.api.internal.ui;

import cn.hotcoco.api.ui.*;
import com.destroystokyo.paper.profile.ProfileProperty;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.IntConsumer;

import static cn.hotcoco.api.ui.UiClick.*;
import static cn.hotcoco.api.ui.UiTone.*;
import static net.kyori.adventure.text.Component.text;

/** 一个正在打开的窗口对应一位玩家。槽位行为只看这份服务端绑定，不信任物品名称或客户端数据。 */
final class MenuView implements InventoryHolder {
    static final String PREVIOUS = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMWRiZWIwZmJjNWU2NjAxZmU1MDQ3MDJjYWZmZGFhYzBlOGVhMTllMTFiY2FkZmJlZTBkMThjODlmNDZiYzFmZCJ9fX0=";
    static final String NEXT = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZWI5Y2VjYzIxZDY3MGMxZmYyNzc4MTc2MjI1ZTI4NTBlMmVlMmY3Y2Y1NDEzYmIxNTY2N2Q5OGRiYjNjZjhiNSJ9fX0=";

    /** 复用两份只读头颅模板，UiButton.of 会复制后再写本页说明。 */
    private static final class Heads {
        static final ItemStack LEFT = head(PREVIOUS);
        static final ItemStack RIGHT = head(NEXT);
    }

    final UUID viewer;
    final Plugin owner;
    final ChestMenu menu;
    final Inventory inventory;
    private final UiButton[] buttons;
    private Page page;
    boolean busy;
    boolean retired;

    MenuView(Plugin owner, UUID viewer, ChestMenu menu) {
        this.owner = owner;
        this.viewer = viewer;
        this.menu = menu;
        var layout = menu.layout();
        this.inventory = Bukkit.createInventory(this, layout.size(), menu.title());
        this.buttons = new UiButton[layout.size()];
        var glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        var meta = glass.getItemMeta();
        meta.displayName(text(" "));
        glass.setItemMeta(meta);
        for (int i = 0; i < layout.size(); i++) if (layout.border(i)) inventory.setItem(i, glass);
        menu.fixed().forEach(this::put);
        render(menu.first().number());
    }

    @Override public Inventory getInventory() { return inventory; }

    UiButton button(int raw) {
        return raw < 0 || raw >= buttons.length ? null : buttons[raw];
    }

    boolean exits(int slot) {
        return menu.kind() == ChestMenu.Kind.CONFIRM || slot == menu.layout().bottomCenter()
                || menu.kind() == ChestMenu.Kind.CHILD && slot == ChestLayout.BACK;
    }

    private void put(int slot, UiButton button) {
        inventory.setItem(slot, button == null ? null : button.display());
        buttons[slot] = button;
    }

    private void render(int requested) {
        if (retired) return;
        var slots = menu.slots();
        Page next = Page.of(menu.first().total(), Math.max(1, slots.size()), requested);
        // 先构造全部条目。若业务渲染器抛出错误，原页面仍可使用。
        var content = new UiButton[next.end() - next.start()];
        for (int n = 0; n < content.length; n++) content[n] = menu.entry(next.start() + n);
        for (int n = 0; n < slots.size(); n++) {
            int slot = slots.get(n);
            if (n < content.length || buttons[slot] != null) put(slot, n < content.length ? content[n] : null);
        }
        page = next;
        // 物品和绑定必须同时替换，尤其是从第二页返回首页时。
        if (menu.showsGuide(page.number())) put(menu.layout().guide(), menu.guide());
        else if (page.hasPrevious()) put(menu.layout().previous(), navigation(false, this::render));
        if (page.multiple()) put(menu.layout().next(), navigation(true, this::render));
    }

    private UiButton navigation(boolean forward, IntConsumer move) {
        boolean active = forward ? page.hasNext() : page.hasPrevious();
        int target = page.number() + (forward ? 1 : -1);
        int edge = forward ? page.pages() : 1;
        var control = UiButton.of(forward ? Heads.RIGHT : Heads.LEFT, forward ? "▶" : "◀",
                forward ? "下一页" : "上一页", active ? PAGE : MUTED)
                .badge("[" + page.number() + " / " + page.pages() + " 页]")
                .field("展示范围", text((page.start() + 1) + " - " + page.end(), UiText.VALUE)
                        .append(text(" / 共 " + page.total() + " 条", UiText.LABEL)));
        if (!active) return control.locked(forward ? "已是最后一页" : "已是第一页");
        return control.on(LEFT, "前往第 " + target + " 页", UiSound.PAGE, p -> move.accept(target))
                .on(RIGHT, "前往第 " + target + " 页", UiSound.PAGE, p -> move.accept(target))
                .on(SHIFT_LEFT, forward ? "直达最后一页" : "直达第一页", UiSound.PAGE, p -> move.accept(edge)).build();
    }

    private static ItemStack head(String texture) {
        var stack = new ItemStack(Material.PLAYER_HEAD);
        var meta = (SkullMeta) stack.getItemMeta();
        var id = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.US_ASCII));
        var profile = Bukkit.createProfileExact(id, null);
        profile.setProperty(new ProfileProperty("textures", texture));
        meta.setPlayerProfile(profile);
        stack.setItemMeta(meta);
        return stack;
    }
}
