package cn.hotcoco.probe;

import cn.hotcoco.api.Databases;
import cn.hotcoco.api.HotcocoAPI;
import cn.hotcoco.api.sql.SqlDatabase;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** 只放在空的验收服。每次开服在专用表中累加一次，便于验证重启。 */
public final class Probe extends JavaPlugin {
    private Databases db;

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
        report("BOOT", increment(db.sqlite()));
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof ConsoleCommandSender) || args.length != 1) return true;
        switch (args[0]) {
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
        return true;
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
