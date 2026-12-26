package cn.hotcoco.probe;

import cn.hotcoco.api.Databases;
import cn.hotcoco.api.HotcocoAPI;
import cn.hotcoco.api.sql.SqlDatabase;
import cn.hotcoco.api.command.HotcocoCommand;
import cn.hotcoco.api.command.Registration;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** 只放在空的验收服。每次开服在专用表中累加一次，便于验证重启。 */
public final class Probe extends JavaPlugin {
    private Databases db;
    private Registration command;

    @Override public void onEnable() {
        // 前置插件若在启动时自行停用，Lophine 仍可能调用本插件的 onEnable。
        if (!getServer().getPluginManager().isPluginEnabled("HotcocoAPI")) {
            getLogger().warning("前置服务未启用，请先检查 HotcocoAPI 的配置。");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        var api = getServer().getServicesManager().load(HotcocoAPI.class);
        if (api == null) {
            getLogger().warning("HotcocoAPI 尚未注册数据库服务，已停止验收。");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        db = api.databases(this);
        api.commands().register(this, "demo", "交互帮助示例", "", new HelpDemo(this, api.ui()));
        command = api.commands().register(this, "probe", "测试数据库和指令", "hotcocoprobe.console",
                new HotcocoCommand() {
                    @Override public void execute(CommandSender sender, List<String> args) {
                        if (!(sender instanceof ConsoleCommandSender) || args.size() != 1) return;
                        if (args.getFirst().equals("unregister")) {
                            command.close();
                            getLogger().info("PROBE UNREGISTERED");
                        } else {
                            runProbe(args.getFirst());
                        }
                    }

                    @Override public List<String> suggest(CommandSender sender, List<String> args) {
                        return List.of("online", "offline", "local", "inventory", "unregister");
                    }
                });
        try {
            api.commands().register(this, "API", "冲突", "", (sender, args) -> {});
            getLogger().severe("PROBE FAILED duplicate");
        } catch (IllegalArgumentException expected) {
            getLogger().info("PROBE DUPLICATE_REJECTED=true");
        }
        api.commands().register(this, "probe-stop", "仅限验收服测试插件卸载", "hotcocoprobe.console",
                (sender, args) -> {
                    if (sender instanceof ConsoleCommandSender) getServer().getPluginManager().disablePlugin(this);
                });
        verifyCommands();
        report("BOOT", increment(db.sqlite()));
    }

    /** 使用实际的 Lophine 命令入口，模拟没有任何管理权限的发送者。 */
    private void verifyCommands() {
        var root = java.util.Objects.requireNonNull(getServer().getPluginCommand("hotcoco"));
        var console = getServer().getConsoleSender();
        var received = new ArrayList<String>();
        var guest = (CommandSender) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{CommandSender.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "hasPermission", "isOp", "isPermissionSet" -> false;
                    case "getName" -> "Guest";
                    case "sendMessage" -> { received.add(java.util.Arrays.toString(args)); yield null; }
                    default -> method.invoke(console, args);
                });
        var features = root.tabComplete(console, "hotcoco", new String[]{""});
        var api = root.tabComplete(console, "hotcoco", new String[]{"API", "s"});
        var probe = root.tabComplete(console, "hotcoco", new String[]{"probe", "on"});
        if (!features.containsAll(List.of("api", "probe")) || !api.equals(List.of("status"))
                || !probe.equals(List.of("online"))) throw new AssertionError("补全失败");
        root.execute(guest, "hotcoco", new String[]{});
        root.execute(guest, "hotcoco", new String[]{"api", "status"});
        if (!root.tabComplete(guest, "hotcoco", new String[]{"api", ""}).isEmpty()
                || root.tabComplete(guest, "hotcoco", new String[]{""}).contains("api")
                || received.stream().anyMatch(s -> s.contains("/hotcoco api") || s.contains("SQLite"))
                || received.stream().noneMatch(s -> s.contains("没有权限"))) {
            throw new AssertionError("无权限的发送者不应看到管理功能");
        }
        if (!root.tabComplete(guest, "hotcoco", new String[]{"demo", "help", "a"}).isEmpty()
                || root.tabComplete(guest, "hotcoco", new String[]{"demo", ""}).contains("admin")
                || !root.tabComplete(console, "hotcoco", new String[]{"demo", "ad"}).equals(List.of("admin"))) {
            throw new AssertionError("不同权限的帮助补全不正确");
        }
        getLogger().info("PROBE PERMISSIONS_AND_TAB=true");
    }

    private void runProbe(String action) {
        switch (action) {
            case "inventory" -> {
                for (var player : getServer().getOnlinePlayers()) {
                    player.getScheduler().run(this, ignored -> {
                        int count = 0;
                        for (var stack : player.getInventory().getContents()) {
                            if (stack != null && !stack.getType().isAir()) count += stack.getAmount();
                        }
                        int cursor = player.getItemOnCursor().getType().isAir() ? 0 : player.getItemOnCursor().getAmount();
                        getLogger().info("PROBE BAG " + player.getName() + " count=" + count + " cursor=" + cursor);
                    }, null);
                }
            }
            case "online" -> {
                report("MYSQL", increment(db.mysql()));
                report("REDIS", db.redis().set("hello", "可可", Duration.ofMinutes(1))
                        .thenCompose(ignored -> db.redis().get("hello"))
                        .thenApply(value -> value.orElseThrow().equals("可可")));
                report("DEFAULT", db.sql().queryOne("SELECT 42", row -> row.getInt(1)).thenApply(v -> v.orElseThrow()));
            }
            case "offline" -> {
                report("LOCAL_DURING_OUTAGE", increment(db.sqlite()));
                expectFailure("MYSQL_OUTAGE", db.mysql().queryOne("SELECT 1", row -> 1));
                expectFailure("REDIS_OUTAGE", db.redis().get("hello"));
            }
            case "local" -> {
                expectFailure("MYSQL_DISABLED", db.mysql().queryOne("SELECT 1", row -> 1));
                expectFailure("REDIS_DISABLED", db.redis().get("hello"));
            }
            default -> getLogger().warning("Unknown verification command");
        }
    }

    private CompletableFuture<Integer> increment(SqlDatabase sql) {
        var table = sql.table("boots");
        return sql.update("CREATE TABLE IF NOT EXISTS " + table + "(id INT PRIMARY KEY, n INT NOT NULL)")
                .thenCompose(ignored -> sql.transaction(tx -> {
                    if (tx.update("UPDATE " + table + " SET n=n+1 WHERE id=1") == 0) {
                        tx.update("INSERT INTO " + table + " VALUES (1, 1)");
                    }
                    return tx.queryOne("SELECT n FROM " + table + " WHERE id=1", row -> row.getInt(1)).orElseThrow();
                }));
    }

    private void expectFailure(String label, CompletableFuture<?> task) {
        report(label, task.handle((value, error) -> error != null));
    }

    private void report(String label, CompletableFuture<?> task) {
        task.whenComplete((value, error) -> {
            if (error == null) getLogger().info("PROBE " + label + "=" + value);
            else {
                if (error instanceof CompletionException) error = error.getCause();
                getLogger().severe("PROBE FAILED " + label + " " + error.getClass().getName());
            }
        });
    }
}
