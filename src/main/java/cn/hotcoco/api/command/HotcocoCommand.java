package cn.hotcoco.api.command;

import org.bukkit.command.CommandSender;

import java.util.List;

/** args 从功能名之后开始。与 Bukkit 一样，补全时尾部的空格对应一个空参数。 */
@FunctionalInterface
public interface HotcocoCommand {
    void execute(CommandSender sender, List<String> args);

    default List<String> suggest(CommandSender sender, List<String> args) {
        return List.of();
    }
}
