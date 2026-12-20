package cn.hotcoco.api.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/** 保留大小写及标点的区别，避免替换为下划线后产生同名表。 */
record Namespace(String id) {
    static Namespace of(String plugin) {
        if (plugin.isBlank()) throw new IllegalArgumentException("插件名不能为空");
        String display = plugin.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "_");
        display = display.substring(0, Math.min(16, display.length()));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(plugin.getBytes(StandardCharsets.UTF_8));
            return new Namespace(display + "_" + HexFormat.of().formatHex(hash, 0, 6));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Java 运行环境缺少 SHA-256", impossible);
        }
    }

    String table(String name) {
        if (!name.matches("[a-z][a-z0-9_]*")) throw new IllegalArgumentException("无效的逻辑表名");
        String result = "hc_" + id + "_" + name;
        if (result.length() > 64) throw new IllegalArgumentException("表名超过 64 个字符，请缩短逻辑表名");
        return result;
    }
}
