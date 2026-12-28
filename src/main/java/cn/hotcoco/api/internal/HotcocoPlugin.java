package cn.hotcoco.api.internal;

import cn.hotcoco.api.Databases;
import cn.hotcoco.api.HotcocoAPI;
import cn.hotcoco.api.command.HotcocoCommand;
import cn.hotcoco.api.command.HelpTopic;
import cn.hotcoco.api.command.HotcocoCommands;
import cn.hotcoco.api.internal.ui.ChestService;
import cn.hotcoco.api.ui.HotcocoUi;
import cn.hotcoco.api.ui.UiText;
import cn.hotcoco.api.ui.UiTone;
import org.bukkit.entity.Player;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.TimeUnit;


/** 负责和 Lophine 对接，数据库实现独立于游戏调度。 */
public final class HotcocoPlugin extends JavaPlugin implements Listener {
    private final CommandRegistry registry = new CommandRegistry();
    private DatabaseHub hub;
    private ChestService ui;
    private ApiMenus menus;
    private String defaultSql;

    @Override public void onEnable() {
        boolean firstStart = !getDataFolder().toPath().resolve("config.yml").toFile().exists();
        saveDefaultConfig();
        Settings settings;
        try {
            var path = getDataFolder().toPath().resolve("config.yml");
            String text = Files.readString(path);
            if (firstStart && !LocalService.supported()) {
                // 仅首次生成非 Linux 配置时关闭内置项，保留旧版的 SQLite 和外部连接能力。
                text = text.replace("  mysql: true", "  mysql: false").replace("  redis: true", "  redis: false");
                Files.writeString(path, text);
                getLogger().info("内置数据库仅支持 Linux x86_64，当前系统默认使用 SQLite。");
            }
            settings = Configuration.read(text, System.getenv());
        } catch (IOException error) {
            disable("无法读取 config.yml，请检查文件和目录权限");
            return;
        } catch (IllegalArgumentException error) {
            disable(error.getMessage());
            return;
        }

        defaultSql = settings.preferMysql() ? "MySQL" : "SQLite";
        hub = new DatabaseHub(getDataFolder().toPath(), settings);
        ui = new ChestService(this);
        menus = new ApiMenus(this, hub, ui, defaultSql);
        getServer().getPluginManager().registerEvents(ui, this);
        registry.register(this, "api", "管理面板、数据库状态和检查", "hotcocoapi.admin", new ApiCommand());
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getServicesManager().register(HotcocoAPI.class, new HotcocoAPI() {
            @Override public Databases databases(Plugin owner) { return hub.open(owner.getName()); }
            @Override public HotcocoCommands commands() { return registry; }
            @Override public HotcocoUi ui() { return ui; }
        }, this, ServicePriority.Normal);
        getLogger().info("数据库服务已注册，默认使用 " + defaultSql + "。输入 /hotcoco api status 查看连接情况。");
        hub.check(getLogger());
        getServer().getAsyncScheduler().runAtFixedRate(this, task -> hub.check(getLogger()),
                30, 30, TimeUnit.SECONDS);
    }

    private void disable(String reason) {
        getLogger().severe(reason + "。为防止数据写入错误的库，HotcocoAPI 已停止。");
        getServer().getPluginManager().disablePlugin(this);
    }

    @EventHandler public void onPluginDisable(PluginDisableEvent event) {
        registry.unregister(event.getPlugin());
        if (ui != null) ui.unregister(event.getPlugin());
    }

    @Override public void onDisable() {
        registry.close();
        if (ui != null) ui.shutdown();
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
        registry.execute(sender, args);
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return registry.suggest(sender, args);
    }

    private final class ApiCommand implements HotcocoCommand {
        @Override public List<HelpTopic> help() {
            return List.of(
                    HelpTopic.command("menu", "打开管理面板").category("管理").when(Player.class::isInstance)
                            .details("查看数据库状态，试用玩家选择与金额、数量调节条。").build(),
                    HelpTopic.command("status", "查看数据库状态").category("管理")
                            .details("查看各库最近一次检查、排队数量、失败次数和内置服务状态。").build(),
                    HelpTopic.command("check", "检查数据库连接").category("管理")
                            .details("立即发起一次后台检查。稍后用 status 查看结果。").build());
        }

        @Override public void execute(CommandSender sender, List<String> args) {
            if (args.size() == 1 && args.getFirst().equalsIgnoreCase("menu") && sender instanceof Player player) {
                menus.main(player);
            } else if (args.size() == 1 && args.getFirst().equalsIgnoreCase("check")) {
                hub.check(getLogger());
                UiText.send(sender, "API", UiTone.INFO, "已安排后台检查，稍后输入 /hotcoco api status 查看结果。");
            } else if (args.isEmpty() || args.size() == 1 && args.getFirst().equalsIgnoreCase("status")) {
                UiText.send(sender, "API", UiTone.INFO, "默认使用 " + defaultSql + " · 每 30 秒检查一次");
                for (String line : hub.status()) UiText.send(sender, "API", UiTone.INFO, line);
            } else {
                UiText.send(sender, "API", UiTone.WARNING, "输入 /hotcoco api help 查看用法。");
            }
        }

        @Override public List<String> suggest(CommandSender sender, List<String> args) {
            return args.size() == 1 ? List.of("status", "check") : List.of();
        }
    }
}
