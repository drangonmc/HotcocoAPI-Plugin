package cn.hotcoco.api.ui;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ControlsTest {
    @Test void noOffPageRenderingAndReservedActionsStayOutOfCapacity() {
        var calls = new AtomicInteger();
        var feature = UiButton.of(Material.BOOK, "✦", "首页").left("刷新", p -> {}).build();
        var menu = ChestMenu.main(Component.text("列表"), feature)
                .leadingAction(feature).notification(UiControls.bell("有新消息", p -> {}))
                .items(1000000, i -> { calls.incrementAndGet(); return feature; }).build();
        assertEquals(0, calls.get());
        assertEquals(27, menu.first().end());
        assertEquals(Material.BELL, menu.fixed().get(8).material());
        assertEquals(Material.HEART_OF_THE_SEA, menu.fixed().get(49).material());
        assertThrows(IllegalArgumentException.class, () -> ChestMenu.main(Component.text("X"), feature)
                .button(45, feature).items(29,i -> feature).build());
        var child = ChestMenu.child(Component.text("列表"), p -> {}, p -> {})
                .slots(10, 11, 12).items(4, i -> feature).build();
        assertEquals(2, child.first().pages());
        assertEquals(Material.ARROW, child.fixed().get(0).material());
        assertEquals(Material.NETHER_STAR, child.fixed().get(49).material());
    }

    @Test void controlsDescribeOnlyAvailableActionsAndUseVanillaMaterials() {
        var sort = UiControls.sort(List.of("时间","名称"), 0,true,p -> {},p -> {},p -> {});
        assertEquals(Material.COMPARATOR,sort.material());
        assertEquals("切换排序方向",sort.binding(UiClick.RIGHT).hint());
        assertEquals(Material.HOPPER, UiControls.filter("",1,p -> {},p -> {}).material());
        var search = UiControls.search("搜索玩家","",28,p -> {},p -> {});
        assertEquals(Material.SPYGLASS, search.material());
        assertNull(search.binding(UiClick.RIGHT));
        var value = new AtomicInteger();
        var control = UiControls.stepper(Material.GRASS_BLOCK,"范围",47,5,50,"格","500 金币",(p,n) -> value.set(n));
        control.binding(UiClick.SHIFT_LEFT).action().accept(null);
        assertEquals(50, value.get());
        var locked = UiControls.danger(Material.TNT,"解散公会","不可撤销","无权限",p -> fail());
        assertTrue(locked.locked());
        assertNull(locked.binding(UiClick.SHIFT_RIGHT));
    }

    @Test void playerSkinComesFromExplicitIdentityAndSurvivesMergedGuides() {
        var id = java.util.UUID.randomUUID();
        var choice = new PlayerChoice(id, "Cocoa", true);
        var panel = UiControls.member(choice, "店主", "").left("查看店铺", p -> {}).build();
        var tips = GuideBook.builder("店铺说明","规则","谁上架谁收款").build();
        assertEquals(id, panel.withGuide(tips).skinId());
        assertEquals(id, UiButton.of(Material.PLAYER_HEAD,"●","卖家").skin(id).build().skinId());
        assertNull(UiButton.of(Material.PLAYER_HEAD,"●","通用按钮").build().skinId());
        assertThrows(IllegalArgumentException.class, () -> UiButton.of(Material.BOOK,"◆","资料").skin(id));
    }

    @Test void confirmationHasExactlyFiveDisplayItemsIncludingNavigation() {
        var dialog = new Confirmation(Component.text("确认"), UiButton.of(Material.BOOK,"◆","建会").build(),
                p -> {},p -> {},p -> true,p -> {},p -> {}).menu();
        assertEquals(3, dialog.layout().rows());
        assertEquals(java.util.Set.of(0,11,13,15,22), dialog.fixed().keySet());
        assertEquals(Material.LIME_DYE, dialog.fixed().get(11).material());
        assertEquals(Material.RED_DYE, dialog.fixed().get(15).material());
    }
}
