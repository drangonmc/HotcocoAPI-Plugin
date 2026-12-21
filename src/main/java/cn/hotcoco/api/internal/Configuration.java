package cn.hotcoco.api.internal;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 不从损坏的文件猜测默认库。异常只包含字段名，避免把密码所在行写入日志。 */
final class Configuration {
    private Configuration() {}

    static Settings read(String text, Map<String, String> environment) {
        Object document;
        try {
            var options = new LoaderOptions();
            options.setAllowDuplicateKeys(false);
            document = new Yaml(new SafeConstructor(options)).load(text);
        } catch (RuntimeException invalid) {
            throw new IllegalArgumentException("config.yml 格式有误，请检查缩进、引号和重复字段");
        }
        if (!(document instanceof Map<?, ?> map)) throw invalid("config.yml");
        var root = new Section("", map);
        var local = root.section("sqlite");
        var mysql = root.section("mysql");
        var redis = root.section("redis");
        var limits = root.section("limits");

        String preferred = root.text("default-sql").toLowerCase(Locale.ROOT);
        boolean sqliteEnabled = local.flag("enabled");
        boolean mysqlEnabled = mysql.flag("enabled");
        boolean redisEnabled = redis.flag("enabled");
        // 旧版没有 embedded 段。不能把已有的连接或数据重定向到一个空库。
        var embedded = map.containsKey("embedded") ? root.section("embedded").embedded() : Settings.Embedded.OFF;
        if (mysqlEnabled && embedded.mysql() || redisEnabled && embedded.redis()) {
            throw new IllegalArgumentException("同一数据库不能同时选择内置和外部服务，请检查 enabled 和 embedded");
        }
        if (!Set.of("sqlite", "mysql").contains(preferred)) throw invalid("default-sql");
        boolean preferMysql = preferred.equals("mysql");
        if (preferMysql ? !(mysqlEnabled || embedded.mysql()) : !sqliteEnabled) {
            throw new IllegalArgumentException("default-sql 选中的数据库未启用，请检查对应的 enabled");
        }

        return new Settings(sqliteEnabled, preferMysql,
                mysqlEnabled ? mysql.mysql(environment) : null,
                redisEnabled ? redis.redis(environment) : null,
                limits.number("queue-capacity", 1, 65536),
                limits.number("timeout-ms", 1000, 60000),
                limits.number("shutdown-seconds", 1, 120), embedded);
    }

    private static IllegalArgumentException invalid(String field) {
        return new IllegalArgumentException("配置项 " + field + " 缺失或格式不正确，请对照默认配置检查");
    }

    private record Section(String prefix, Map<?, ?> values) {
        Section section(String key) {
            if (!(values.get(key) instanceof Map<?, ?> map)) throw invalid(prefix + key);
            return new Section(prefix + key + ".", map);
        }

        boolean flag(String key) {
            if (!(values.get(key) instanceof Boolean value)) throw invalid(prefix + key);
            return value;
        }

        String text(String key) {
            if (!(values.get(key) instanceof String value)) throw invalid(prefix + key);
            return value;
        }

        String required(String key) {
            String value = text(key).trim();
            if (value.isEmpty()) throw invalid(prefix + key);
            return value;
        }

        int number(String key, int min, int max) {
            if (!(values.get(key) instanceof Integer value) || value < min || value > max) {
                throw new IllegalArgumentException(prefix + key + " 必须是 " + min + " 到 " + max + " 之间的整数");
            }
            return value;
        }

        String password(Map<String, String> environment) {
            String key = text("password-env").trim();
            if (key.isEmpty()) return text("password");
            String secret = environment.get(key);
            if (secret == null || secret.isEmpty()) throw invalid(prefix + "password-env");
            return secret;
        }

        Settings.Embedded embedded() {
            var result = new Settings.Embedded(flag("mysql"), flag("redis"),
                    number("mysql-port", 1024, 65535), number("redis-port", 1024, 65535),
                    number("mysql-buffer-mib", 16, 4096), number("redis-memory-mib", 4, 4096),
                    number("startup-seconds", 15, 600));
            if (result.mysql() && result.redis() && result.mysqlPort() == result.redisPort()) {
                throw new IllegalArgumentException("内置 MySQL 和 Redis 不能使用同一个端口");
            }
            return result;
        }

        Settings.Mysql mysql(Map<String, String> environment) {
            String ssl = required("ssl-mode").toUpperCase(Locale.ROOT);
            if (!Set.of("VERIFY_IDENTITY", "VERIFY_CA", "REQUIRED", "DISABLED").contains(ssl)) {
                throw invalid(prefix + "ssl-mode");
            }
            String database = required("database");
            if (!database.matches("[a-zA-Z0-9_-]{1,64}")) throw invalid(prefix + "database");
            String host = required("host");
            if (!host.matches("[a-zA-Z0-9_.:-]+")) throw invalid(prefix + "host");
            return new Settings.Mysql(host, number("port", 1, 65535), database,
                    required("user"), password(environment), ssl, number("connections", 1, 32));
        }

        Settings.Redis redis(Map<String, String> environment) {
            String keyPrefix = required("prefix");
            if (!keyPrefix.matches("[a-zA-Z0-9_.-]{1,64}")) throw invalid(prefix + "prefix");
            return new Settings.Redis(required("host"), number("port", 1, 65535), text("user"),
                    password(environment), number("database", 0, 65535), flag("tls"),
                    number("connections", 1, 32), keyPrefix);
        }
    }
}
