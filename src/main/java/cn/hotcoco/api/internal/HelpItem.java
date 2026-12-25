package cn.hotcoco.api.internal;

import cn.hotcoco.api.command.HelpTopic;

/** 全服帮助按功能分组，进入单个插件后改用该插件提供的分类。 */
record HelpItem(String feature, String category, HelpTopic topic, String permission, boolean overview) {
    HelpItem(String feature, String category, HelpTopic topic) {
        this(feature, category, topic, "", false);
    }

    String access() {
        if (!topic.permission().isEmpty()) return topic.permission();
        return permission.isEmpty() ? "可使用" : permission;
    }
    String path() { return "/hotcoco " + feature + (overview ? "" : " " + topic.name()); }
    String id() { return overview ? feature : feature + "." + topic.name(); }
    String usage() { return (path() + " " + topic.arguments()).stripTrailing(); }
    String example() { return (path() + " " + topic.example()).stripTrailing(); }
}
