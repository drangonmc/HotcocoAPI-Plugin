package cn.hotcoco.api.internal.ui;

import cn.hotcoco.api.ui.*;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import net.kyori.adventure.audience.Audience;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.logging.Level;

/** 所有受管菜单共用一组监听器，仅处理本框架的持有者。 */
public final class ChestService implements HotcocoUi, Listener {
    private final Plugin api;
    private final PlayerDirectory directory;
    private final Map<UUID, MenuView> views = new ConcurrentHashMap<>();
    private final Map<UUID, SearchDialog> prompts = new ConcurrentHashMap<>();
    private record Request(Plugin owner, UUID token) {}
    private final Map<UUID, Request> requests = new ConcurrentHashMap<>();
    private volatile boolean stopped;

    public ChestService(Plugin api) {
        this.api = api;
        directory = new PlayerDirectory(api);
        for (var player : api.getServer().getOnlinePlayers()) {
            later(api, player, () -> LocalSkins.remember(player));
        }
    }

    private boolean active(Plugin owner, Player viewer) {
        return !stopped && owner.isEnabled() && viewer.isOnline();
    }

    private void later(Plugin owner, Player viewer, Runnable work) {
        if (stopped || !owner.isEnabled()) return;
        viewer.getScheduler().execute(api, () -> {
            if (!active(owner, viewer)) return;
            try {
                work.run();
            } catch (RuntimeException error) {
                owner.getLogger().log(Level.WARNING, "箱子界面操作失败", error);
                UiText.send(viewer, "菜单", UiTone.DANGER, "操作未完成，请重试或联系管理员。");
            }
        }, null, 1L);
    }

    @Override public void open(Plugin owner, Player viewer, ChestMenu menu) {
        later(owner, viewer, () -> display(owner, viewer, menu));
    }

    private void display(Plugin owner, Player viewer, ChestMenu menu) {
        if (!menu.allowed(viewer)) {
            denied(viewer);
            return;
        }
        var view = new MenuView(owner, viewer.getUniqueId(), menu);
        var opened = viewer.openInventory(view.inventory);
        if (opened != null && opened.getTopInventory().getHolder(false) == view) {
            views.put(view.viewer, view);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof MenuView view)) return;
        boolean cancelled = event.isCancelled();
        event.setCancelled(true);
        if (cancelled || view.retired || view.busy || !(event.getWhoClicked() instanceof Player player)
                || views.get(player.getUniqueId()) != view) return;
        int slot = event.getRawSlot();
        UiButton button = view.button(slot);
        if (button == null) return;
        UiClick click = switch (event.getClick()) {
            case LEFT -> UiClick.LEFT;
            case RIGHT -> UiClick.RIGHT;
            case SHIFT_LEFT -> UiClick.SHIFT_LEFT;
            case SHIFT_RIGHT -> UiClick.SHIFT_RIGHT;
            default -> null;
        };
        if (click == null) return;
        var binding = button.binding(click);
        if (binding == null && !button.locked()) return;
        view.busy = true;
        later(view.owner, player, () -> {
            if (view.retired || views.get(view.viewer) != view
                    || player.getOpenInventory().getTopInventory().getHolder(false) != view) return;
            if (!view.menu.allowed(player)) {
                player.closeInventory();
                denied(player);
                return;
            }
            try {
                if (binding == null) {
                    UiSound.DENIED.play(player);
                    return;
                }
                if (view.exits(slot)) {
                    // 先让整个窗口失效再回调，连点、重复数据包都不能再次确认。
                    view.retired = true;
                    views.remove(view.viewer, view);
                    player.closeInventory();
                }
                binding.sound().play(player);
                binding.action().accept(player);
            } finally {
                view.busy = false;
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof MenuView) event.setCancelled(true);
    }

    @EventHandler public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder(false) instanceof MenuView view) {
            view.retired = true;
            views.remove(view.viewer, view);
            requests.remove(view.viewer);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        requests.remove(id);
        prompts.remove(id);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        LocalSkins.remember(event.getPlayer());
    }

    @EventHandler public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        prompts.remove(id);
        requests.remove(id);
        views.remove(id);
        LocalSkins.leave(id);
        directory.left(event.getPlayer());
    }

    @Override public void search(Plugin owner, Player viewer, String title, String initial,
                                 BiConsumer<Player, String> submit, Consumer<Player> cancel) {
        later(owner, viewer, () -> {
            viewer.closeInventory();
            UUID id = viewer.getUniqueId();
            requests.remove(id);
            var dialog = new SearchDialog(owner, submit, cancel);
            prompts.put(id, dialog);
            ((Audience) viewer).showDialog(dialog.create(title, initial));
            String token = dialog.token();
            viewer.getScheduler().runDelayed(api, task -> prompts.computeIfPresent(id,
                    (key, current) -> current.token().equals(token) ? null : current), null, 1200L);
        });
    }

    @EventHandler public void onDialog(PlayerCustomClickEvent event) {
        if (!event.getIdentifier().namespace().equals("hotcoco")
                || !(event.getCommonConnection() instanceof PlayerGameConnection game)) return;
        Player viewer = game.getPlayer();
        UUID id = viewer.getUniqueId();
        var prompt = prompts.get(id);
        if (prompt == null) return;
        boolean submit = event.getIdentifier().equals(prompt.id(true));
        if (!submit && !event.getIdentifier().equals(prompt.id(false))) return;
        if (!prompts.remove(id, prompt)) return;
        var response = event.getDialogResponseView();
        String text = submit && response != null ? response.getText(SearchDialog.FIELD) : null;
        later(prompt.owner(), viewer, () -> {
            if (text == null) prompt.cancel().accept(viewer);
            else if (text.length() > 64 || text.codePoints().anyMatch(Character::isISOControl)) {
                UiText.send(viewer, "搜索", UiTone.WARNING, "请使用不超过 64 个字符的单行关键词。");
                prompt.cancel().accept(viewer);
            } else prompt.submit().accept(viewer, text.strip());
        });
    }

    @Override public void pick(Plugin owner, Player viewer, PlayerPicker picker) {
        later(owner, viewer, () -> {
            if (!picker.access().test(viewer)) { denied(viewer); return; }
            awaitList(owner, viewer, directory.list(viewer, picker),
                    roster -> showPlayers(owner, viewer, picker, roster, roster, ""));
        });
    }

    private void awaitList(Plugin owner, Player viewer, CompletableFuture<List<PlayerChoice>> future,
                           Consumer<List<PlayerChoice>> ready) {
        UUID id = viewer.getUniqueId();
        Request token = new Request(owner, UUID.randomUUID());
        requests.put(id, token);
        future.whenComplete((values, error) -> {
            if (stopped || !owner.isEnabled()) {
                requests.remove(id, token);
                return;
            }
            later(owner, viewer, () -> {
                if (!requests.remove(id, token)) return;
                if (error != null) {
                    api.getLogger().log(Level.WARNING, "读取选人名单失败", error);
                    UiText.send(viewer, "选人", UiTone.DANGER, "名单暂时不可用，请稍后重试。");
                } else ready.accept(values);
            });
        });
    }

    private void showPlayers(Plugin owner, Player viewer, PlayerPicker picker, List<PlayerChoice> roster,
                             List<PlayerChoice> filtered, String keyword) {
        var search = UiControls.search("搜索玩家", keyword, filtered.size(), p ->
                search(owner, p, "搜索玩家", keyword, (who, term) ->
                        awaitList(owner, who, directory.filter(roster, term),
                                found -> showPlayers(owner, who, picker, roster, found, term)),
                        who -> showPlayers(owner, who, picker, roster, filtered, keyword)),
                p -> showPlayers(owner, p, picker, roster, roster, ""));
        var builder = ChestMenu.child(picker.title(), picker.back(), picker.home())
                .access(picker.access()).button(ChestLayout.TOP_CENTER, search);
        if (picker.guide() != null) builder.guide(picker.guide());
        if (filtered.isEmpty()) {
            builder.button(22, UiButton.of(org.bukkit.Material.PAPER, "○", "未找到玩家", UiTone.MUTED)
                    .description("点击上方望远镜重新搜索").build());
        } else {
            builder.items(filtered.size(), index -> {
                var choice = filtered.get(index);
                return UiControls.member(choice, "", "")
                        .field("UUID", choice.id().toString())
                        .left(picker.hint(), player -> select(player, picker, choice)).build();
            });
        }
        display(owner, viewer, builder.build());
    }

    private void select(Player viewer, PlayerPicker picker, PlayerChoice choice) {
        var online = api.getServer().getPlayer(choice.id());
        viewer.closeInventory();
        if (online != null && !viewer.canSee(online)) { denied(viewer); return; }
        var current = online == null ? new PlayerChoice(choice.id(), choice.name())
                : new PlayerChoice(choice.id(), online.getName(), true);
        picker.selected().accept(viewer, current);
    }

    private static void denied(Player viewer) {
        UiSound.DENIED.play(viewer);
        UiText.send(viewer, "菜单", UiTone.WARNING, "当前操作已不可用。");
    }

    public void unregister(Plugin owner) {
        prompts.values().removeIf(prompt -> prompt.owner() == owner);
        requests.values().removeIf(request -> request.owner() == owner);
        for (var view : views.values()) {
            if (view.owner != owner || !views.remove(view.viewer, view)) continue;
            var viewer = api.getServer().getPlayer(view.viewer);
            if (viewer != null && api.isEnabled()) {
                later(api, viewer, () -> {
                    if (viewer.getOpenInventory().getTopInventory().getHolder(false) == view) viewer.closeInventory();
                });
            }
        }
    }

    public void shutdown() {
        stopped = true;
        prompts.clear();
        requests.clear();
        views.clear();
        LocalSkins.clear();
        directory.close();
    }
}
