package cn.hotcoco.api.command;

import org.bukkit.plugin.Plugin;

/** 所有插件共用 /hotcoco。功能名不区分大小写，重复注册会抛出 IllegalArgumentException。 */
public interface HotcocoCommands {
    /**
     * @param owner 注册功能的插件实例
     * @param feature 功能名，以字母开头，只包含英文字母、数字、下划线或短横线
     * @param description 根命令帮助中显示的说明
     * @param permission 执行、帮助和补全共用的权限节点。空字符串表示公开
     * @param handler 功能内部的执行和补全逻辑
     */
    Registration register(Plugin owner, String feature, String description, String permission, HotcocoCommand handler);
}
