package cn.hotcoco.api.internal;

import cn.hotcoco.api.Databases;
import cn.hotcoco.api.redis.RedisDatabase;
import cn.hotcoco.api.sql.SqlDatabase;
import com.zaxxer.hikari.HikariDataSource;
import redis.clients.jedis.RedisClient;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** 生命周期与整个 HotcocoAPI 插件一致。每个后端最多创建一份连接池。 */
final class DatabaseHub implements AutoCloseable {
    private final Settings settings;
    private final Backend<HikariDataSource> sqlite;
    private final Backend<HikariDataSource> mysql;
    private final Backend<RedisClient> redis;
    private final List<Backend<?>> backends;
    private final LocalMysql localMysql;
    private final LocalRedis localRedis;

    DatabaseHub(Path directory, Settings settings) {
        this.settings = settings;
        int limit = settings.queueCapacity();
        int timeout = settings.timeoutMs();
        var database = settings.mysql();
        var cache = settings.redis();
        sqlite = new Backend<>("SQLite", settings.sqliteEnabled() ? 1 : 0, limit,
                () -> Clients.sqlite(directory, timeout));
        var embedded = settings.embedded();
        localMysql = embedded.mysql() ? new LocalMysql(directory, embedded) : null;
        localRedis = embedded.redis() ? new LocalRedis(directory, embedded) : null;
        if (localMysql != null) {
            mysql = new Backend<>("MySQL", 3, limit, () -> Clients.mysql(localMysql.connection(), timeout), localMysql);
        } else {
            mysql = new Backend<>("MySQL", database == null ? 0 : database.connections(), limit,
                    () -> Clients.mysql(database, timeout));
        }
        if (localRedis != null) {
            redis = new Backend<>("Redis", 2, limit, () -> Clients.redis(localRedis.connection(), timeout), localRedis);
        } else {
            redis = new Backend<>("Redis", cache == null ? 0 : cache.connections(), limit,
                    () -> Clients.redis(cache, timeout));
        }
        backends = List.of(sqlite, mysql, redis);
    }

    static DatabaseHub local(Path directory) {
        return new DatabaseHub(directory, new Settings(true, false, null, null, 512, 4000, 10));
    }

    Databases open(String plugin) {
        var namespace = Namespace.of(plugin);
        var local = new ScopedSql(namespace, SqlDatabase.Dialect.SQLITE, sqlite);
        var remote = new ScopedSql(namespace, SqlDatabase.Dialect.MYSQL, mysql);
        String prefix = settings.redis() == null ? "hotcoco" : settings.redis().prefix();
        var cache = new ScopedRedis(prefix + ":" + namespace.id() + ":", redis);
        return new Scope(settings.preferMysql() ? remote : local, local, remote, cache);
    }

    private record Scope(SqlDatabase sql, SqlDatabase sqlite, SqlDatabase mysql, RedisDatabase redis)
            implements Databases {}

    void check(java.util.logging.Logger logger) {
        sqlite.check(DatabaseHub::ping, logger);
        mysql.check(DatabaseHub::ping, logger);
        redis.check(client -> "PONG".equals(client.ping()), logger);
    }

    private static boolean ping(HikariDataSource pool) throws java.sql.SQLException {
        try (var connection = pool.getConnection();
             var statement = connection.prepareStatement("SELECT 1");
             var rows = statement.executeQuery()) {
            return rows.next() && rows.getInt(1) == 1;
        }
    }

    List<String> status() {
        var lines = new java.util.ArrayList<String>();
        for (var backend : backends) lines.add(backend.status());
        if (localMysql != null) lines.add(localMysql.status());
        if (localRedis != null) lines.add(localRedis.status());
        return List.copyOf(lines);
    }

    @Override public void close() {
        var drains = backends.stream().map(Backend::drain).toArray(CompletableFuture[]::new);
        try {
            CompletableFuture.allOf(drains).get(settings.shutdownSeconds(), TimeUnit.SECONDS);
        } catch (Exception error) {
            backends.forEach(Backend::abort);
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("数据库未正常关闭，部分写入结果未知，请核对后再重试", error);
        }
    }
}
