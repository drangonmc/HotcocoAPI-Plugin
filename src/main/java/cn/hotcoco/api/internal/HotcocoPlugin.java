package cn.hotcoco.api.internal;

import cn.hotcoco.api.HotcocoAPI;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** 负责和 Lophine 对接。数据库实现不依赖 Bukkit 的游戏调度。 */
public final class HotcocoPlugin extends JavaPlugin {
    private DatabaseHub hub;
    private String defaultSql;

    @Override public void onEnable() {
        saveDefaultConfig();
        Settings settings;
        try {
            var path = getDataFolder().toPath().resolve("config.yml");
            settings = Configuration.read(Files.readString(path), System.getenv());
        } catch (IOException error) {
            disable("无法读取 config.yml，请检查文件和目录权限");
            return;
        } catch (IllegalArgumentException error) {
            disable(error.getMessage());
            return;
        }

        defaultSql = settings.preferMysql() ? "MySQL" : "SQLite";
        hub = new DatabaseHub(getDataFolder().toPath(), settings);
        getServer().getServicesManager().register(HotcocoAPI.class, owner -> hub.open(owner.getName()),
                this, ServicePriority.Normal);
        getLogger().info("数据库服务已注册，默认使用 " + defaultSql + "。输入 /hotcocoapi status 查看连接情况。");
        hub.check(getLogger());
        getServer().getAsyncScheduler().runAtFixedRate(this, task -> hub.check(getLogger()),
                30, 30, TimeUnit.SECONDS);
    }

    private void disable(String reason) {
        getLogger().severe(reason + "。为防止数据写入错误的库，HotcocoAPI 已停止。");
        getServer().getPluginManager().disablePlugin(this);
    }

    @Override public void onDisable() {
        if (hub == null) return;
        getServer().getAsyncScheduler().cancelTasks(this);
        getServer().getServicesManager().unregisterAll(this);
        try {
            hub.close();
            getLogger().info("已处理完等待中的数据库任务，连接已关闭。");
        } catch (IllegalStateException failure) {
            getLogger().severe(failure.getMessage());
        }
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("check")) {
            hub.check(getLogger());
            tell(sender, "已安排后台检查，稍后输入 /hotcocoapi status 查看结果。");
        } else if (args.length == 0 || (args.length == 1 && args[0].equalsIgnoreCase("status"))) {
            tell(sender, "HotcocoAPI · 默认使用 " + defaultSql + " · 每 30 秒检查一次");
            for (String line : hub.status()) tell(sender, line);
        } else {
            tell(sender, "可用命令 /hotcocoapi status 和 /hotcocoapi check");
        }
        return true;
    }

    private static void tell(Audience target, String text) {
        target.sendMessage(Component.text(text));
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) return List.of();
        return List.of("status", "check").stream()
                .filter(word -> word.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
    }
}
