package cn.hotcoco.api.internal.ui;

import cn.hotcoco.api.ui.PlayerChoice;
import cn.hotcoco.api.ui.PlayerPicker;
import org.bukkit.Server;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;

/** 同一时间只扫描一次。无玩家选人时不启动扫描或周期任务。 */
final class PlayerDirectory {
    private final Path world;
    private final Path cache;
    private final Server server;
    private final org.bukkit.plugin.Plugin owner;
    private final ExecutorService io = Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual().name("HotcocoAPI-directory-", 1).factory());
    private final Map<UUID, String> recentlyLeft = new ConcurrentHashMap<>();
    private CompletableFuture<Map<UUID, String>> snapshot;
    private long expires;

    PlayerDirectory(org.bukkit.plugin.Plugin owner) {
        this.owner = owner;
        this.server = owner.getServer();
        Path folder = server.getWorlds().getFirst().getWorldFolder().toPath().toAbsolutePath().normalize();
        // 26.3 的维度目录可能位于世界根目录下的 dimensions/minecraft/overworld。
        if (folder.endsWith(Path.of("dimensions", "minecraft", "overworld"))) {
            folder = folder.getParent().getParent().getParent();
        }
        world = folder;
        cache = Path.of("usercache.json").toAbsolutePath();
    }

    synchronized void left(Player player) {
        if (snapshot != null) recentlyLeft.put(player.getUniqueId(), player.getName());
    }

    private synchronized CompletableFuture<Map<UUID, String>> records() {
        if (snapshot == null || snapshot.isDone() && (snapshot.isCompletedExceptionally() || System.nanoTime() >= expires)) {
            recentlyLeft.clear();
            snapshot = CompletableFuture.supplyAsync(() -> {
                try {
                    return LocalPlayers.load(world, cache);
                } catch (IOException failure) {
                    throw new UncheckedIOException(failure);
                }
            }, io);
            expires = System.nanoTime() + TimeUnit.MINUTES.toNanos(1);
            long expected = expires;
            server.getAsyncScheduler().runDelayed(owner, task -> expire(expected), 1, TimeUnit.MINUTES);
        }
        return snapshot;
    }

    private synchronized void expire(long expected) {
        if (expires == expected && snapshot != null && snapshot.isDone()) {
            snapshot = null;
            recentlyLeft.clear();
        }
    }

    CompletableFuture<List<PlayerChoice>> list(Player viewer, PlayerPicker picker) {
        var online = new HashMap<UUID, String>();
        var invisible = new HashSet<UUID>();
        for (Player player : server.getOnlinePlayers()) {
            if (viewer.canSee(player)) online.put(player.getUniqueId(), player.getName());
            else invisible.add(player.getUniqueId());
        }
        var offline = picker.usesServerList() ? records() : CompletableFuture.<Map<UUID, String>>completedFuture(Map.of());
        return offline.thenApplyAsync(index -> {
            var result = new ArrayList<PlayerChoice>();
            if (picker.usesServerList()) {
                index.forEach((id, name) -> result.add(new PlayerChoice(id, name)));
                recentlyLeft.forEach((id, name) -> result.add(new PlayerChoice(id, name)));
                online.forEach((id, name) -> result.add(new PlayerChoice(id, name, true)));
            } else {
                for (var candidate : picker.candidates()) {
                    var id = candidate.id();
                    result.add(new PlayerChoice(id, online.getOrDefault(id, candidate.name()), online.containsKey(id)));
                }
            }
            result.removeIf(candidate -> invisible.contains(candidate.id()));
            return Candidates.sorted(result);
        }, io);
    }

    CompletableFuture<List<PlayerChoice>> filter(List<PlayerChoice> values, String keyword) {
        return CompletableFuture.supplyAsync(() -> Candidates.filter(values, keyword), io);
    }

    synchronized void close() {
        io.shutdownNow();
        snapshot = null;
        recentlyLeft.clear();
    }
}
