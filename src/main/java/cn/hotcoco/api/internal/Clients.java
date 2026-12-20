package cn.hotcoco.api.internal;

import com.mysql.cj.jdbc.MysqlDataSource;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.sqlite.SQLiteDataSource;
import redis.clients.jedis.Connection;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.RedisClient;

import javax.net.ssl.SSLParameters;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;

/** 在对应数据库的工作线程上首次创建，启动期间不在游戏线程等待网络。 */
final class Clients {
    private Clients() {}

    static HikariDataSource sqlite(Path directory, int timeout) {
        var pool = pool("SQLite", 1, timeout);
        // 直接传入数据源，避免 Hikari 的通用 URL 适配器修改全服 DriverManager 超时。
        var source = new SQLiteDataSource();
        source.setUrl("jdbc:sqlite:" + directory.resolve("hotcoco.db").toAbsolutePath());
        source.setJournalMode("WAL");
        source.setSynchronous("FULL");
        source.setEnforceForeignKeys(true);
        source.setBusyTimeout(timeout);
        pool.setDataSource(source);
        return pool;
    }

    static HikariDataSource mysql(Settings.Mysql config, int timeout) throws SQLException {
        // Connector/J 9.2 的 getLoginTimeout 固定返回 0。连接池会据此在停服时立即放弃等待。
        var source = new MysqlDataSource() {
            @Override public int getLoginTimeout() {
                return Math.ceilDiv(timeout, 1000);
            }
        };
        source.setServerName(config.host());
        source.setPort(config.port());
        source.setDatabaseName(config.database());
        source.setUser(config.user());
        source.setPassword(config.password());
        source.setSslMode(config.sslMode());
        source.setConnectTimeout(timeout);
        source.setSocketTimeout(timeout);
        source.setCachePrepStmts(true);
        source.setPrepStmtCacheSize(128);
        var pool = pool("MySQL", config.connections(), timeout);
        pool.setDataSource(source);
        return pool;
    }

    private static HikariDataSource pool(String name, int size, int timeout) {
        var pool = new HikariDataSource();
        pool.setPoolName("HotcocoAPI-" + name);
        pool.setMaximumPoolSize(size);
        pool.setMinimumIdle(1);
        pool.setConnectionTimeout(timeout);
        pool.setValidationTimeout(Math.min(1000, timeout / 2));
        pool.setInitializationFailTimeout(-1);
        return pool;
    }

    static RedisClient redis(Settings.Redis config, int timeout) {
        var client = DefaultJedisClientConfig.builder()
                .connectionTimeoutMillis(timeout).socketTimeoutMillis(timeout)
                .database(config.database());
        if (!config.user().isEmpty()) client.user(config.user());
        if (!config.password().isEmpty()) client.password(config.password());
        if (config.tls()) {
            var parameters = new SSLParameters();
            parameters.setEndpointIdentificationAlgorithm("HTTPS");
            client.ssl(true).sslParameters(parameters);
        }
        var pool = new GenericObjectPoolConfig<Connection>();
        pool.setMaxTotal(config.connections());
        pool.setMaxIdle(config.connections());
        pool.setMaxWait(Duration.ofMillis(timeout));
        pool.setJmxEnabled(false);
        return RedisClient.builder().hostAndPort(config.host(), config.port())
                .clientConfig(client.build()).poolConfig(pool).build();
    }
}
