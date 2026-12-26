package cn.hotcoco.probe;

import cn.hotcoco.api.command.HelpTopic;
import cn.hotcoco.api.command.HotcocoCommand;
import cn.hotcoco.api.text.Gradient;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import cn.hotcoco.api.ui.HotcocoUi;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** 独立测试服示例。除打开展示箱子外，所有示例操作都只回显，不改变任何玩家数据。 */
final class HelpDemo implements HotcocoCommand {
    private final Plugin owner;
    private static final Gradient GOLD = Gradient.hex("#FDBA74", "#F472B6", "#818CF8");
    private final HotcocoUi ui;
    private static final List<HelpTopic> TOPICS = List.of(
            HelpTopic.command("menu", "打开展示箱子").details("预览渐变标题、物品名称和说明。").build(),
            HelpTopic.command("home", "查看家园").arguments("[名称]").example("base").build(),
            HelpTopic.command("sethome", "设置家园").arguments("<名称>").category("领地")
                    .details("为当前位置取一个名字。验收示例只回显，不更改坐标。")
                    .example("base").aliases("sh").cooldown("10 秒").build(),
            HelpTopic.command("tpa", "发送传送请求").arguments("<玩家>").example("Cocoa").build(),
            HelpTopic.command("pay", "玩家转账").category("经济").arguments("<玩家> <金额>").example("Cocoa 10").build(),
            HelpTopic.command("wallet", "查看余额").category("经济").build(),
            HelpTopic.command("top", "财富排行").category("经济").arguments("[页码]").build(),
            HelpTopic.command("claim", "查询领地").category("领地").build(),
            HelpTopic.command("trust", "添加领地成员").category("领地").arguments("<玩家>").build(),
            HelpTopic.command("admin", "管理设置").category("管理").permission("hotcocoprobe.console").build(),
            HelpTopic.command("reload", "重载配置").category("管理").permission("hotcocoprobe.console").build(),
            HelpTopic.command("audit", "检查账目").category("管理").permission("hotcocoprobe.console").build());

    HelpDemo(Plugin owner, HotcocoUi ui) { this.owner = owner; this.ui = ui; }

    @Override public String helpTitle() { return "可可小镇"; }
    @Override public List<HelpTopic> help() { return TOPICS; }

    @Override public void execute(CommandSender sender, List<String> args) {
        Audience target = sender;
        if (args.isEmpty()) {
            target.sendMessage(Component.text("/hotcoco demo help"));
            return;
        }
        if (args.getFirst().equals("menu") && sender instanceof Player player) {
            new MenuDemo(owner, ui).main(player);
        }
        target.sendMessage(GOLD.text("可可示例").append(Component.text(" · DEMO " + String.join(" ", args))));
    }
}
