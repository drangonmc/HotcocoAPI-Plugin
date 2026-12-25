package cn.hotcoco.api.command;

import org.bukkit.command.CommandSender;

import java.util.List;

/** args 从功能名之后开始。与 Bukkit 一样，补全时尾部的空格对应一个空参数。 */
@FunctionalInterface
public interface HotcocoCommand {
    void execute(CommandSender sender, List<String> args);

    /** 分插件帮助的标题，留空使用注册插件名。 */
    default String helpTitle() { return ""; }

    /** 只调用一次。新功能必须提供完整条目。旧版实现默认进入兼容模式。 */
    default List<HelpTopic> help() {
        return List.of();
    }

    default List<String> suggest(CommandSender sender, List<String> args) {
        return List.of();
    }
}
