package cn.hotcoco.api;

import cn.hotcoco.api.command.HotcocoCommands;
import cn.hotcoco.api.ui.HotcocoUi;
import org.bukkit.plugin.Plugin;

/**
 * 通过 Bukkit 的 ServicesManager 加载，在接入插件启用时取得一次即可。
 * 调用者只持有自己的操作入口，不持有或关闭公共连接池。
 */
public interface HotcocoAPI {
    Databases databases(Plugin owner);
    HotcocoCommands commands();
    HotcocoUi ui();
}
