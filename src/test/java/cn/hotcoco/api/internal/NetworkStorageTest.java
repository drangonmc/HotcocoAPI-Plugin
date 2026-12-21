package cn.hotcoco.api.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.*;

/** 只对明确指定的本机临时实例运行。普通构建不需要网络数据库。 */
class NetworkStorageTest {
    @TempDir Path directory;

    @Test
    void disabledBackendsFailWithoutFallingBackToLocalData() {
        try (var hub = DatabaseHub.local(directory)) {
            var db = hub.open("Example");
            assertTrue(db.sql().enabled());
            assertEquals(cn.hotcoco.api.sql.SqlDatabase.Dialect.SQLITE, db.sql().dialect());
            assertFalse(db.mysql().enabled());
            assertFalse(db.redis().enabled());
            assertThrows(CompletionException.class, () -> db.mysql().update("CREATE TABLE never_written (n INT)").join());
            assertThrows(CompletionException.class, () -> db.redis().get("sample").join());
            assertEquals(0, db.sql().queryOne("SELECT COUNT(*) FROM sqlite_schema WHERE name = 'never_written'",
                    row -> row.getInt(1)).join().orElseThrow());
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "HC_TEST_MYSQL_PORT", matches = "[0-9]+")
    void mysqlIsSelectedExplicitlyAndFailedTransferRollsBack() throws Exception {
        var mysql = new Settings.Mysql("127.0.0.1", port("MYSQL"),
                System.getenv().getOrDefault("HC_TEST_MYSQL_DATABASE", "hotcoco_test"),
                System.getenv().getOrDefault("HC_TEST_MYSQL_USER", "hc_test"),
                System.getenv("HC_TEST_MYSQL_PASSWORD"), "REQUIRED", 3);
        // 和默认部署一致。包含首次建立加密连接的时间。
        var settings = new Settings(true, true, mysql, null, 64, 5000, 10);
        try (var hub = new DatabaseHub(directory, settings)) {
            var db = hub.open("Test");
            var sql = db.sql();
            assertEquals(cn.hotcoco.api.sql.SqlDatabase.Dialect.MYSQL, sql.dialect());
            assertTrue(sql.enabled());
            String table = sql.table("t" + UUID.randomUUID().toString().replace("-", ""));
            sql.update("CREATE TABLE " + table + " (id INT PRIMARY KEY, note VARCHAR(80)) ENGINE=InnoDB").join();
            try {
                db.mysql().update("INSERT INTO " + table + " VALUES (?, ?)", 1, "公会🎉").join();
                var failed = sql.transaction(tx -> {
                    tx.update("DELETE FROM " + table);
                    throw new IllegalStateException("模拟写入中断");
                });
                assertThrows(CompletionException.class, failed::join);
                assertEquals("公会🎉", sql.queryOne("SELECT note FROM " + table, r -> r.getString(1)).join().orElseThrow());
                assertThrows(CompletionException.class, () -> db.sqlite().query("SELECT * FROM " + table, r -> 1).join());
            } finally {
                sql.update("DROP TABLE " + table).join();
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "HC_TEST_REDIS_PORT", matches = "[0-9]+")
    void redisNamespacesAtomicWritesAndExpiry() throws Exception {
        var redis = new Settings.Redis("127.0.0.1", port("REDIS"), "", System.getenv("HC_TEST_REDIS_PASSWORD"),
                0, false, 2, "hc-test");
        var settings = new Settings(true, false, null, redis, 64, 3000, 10);
        try (var hub = new DatabaseHub(directory, settings)) {
            var guild = hub.open("Guild").redis();
            assertTrue(guild.enabled());
            var bank = hub.open("Bank").redis();
            String key = UUID.randomUUID().toString();
            assertTrue(guild.setIfAbsent(key, "中文", Duration.ofSeconds(5)).join());
            assertFalse(guild.setIfAbsent(key, "覆盖", Duration.ofSeconds(5)).join());
            assertEquals(Optional.of("中文"), guild.get(key).join());
            assertTrue(bank.get(key).join().isEmpty());
            assertEquals(5L, bank.increment(key, 5).join());
            assertEquals(7L, bank.increment(key, 2).join());
            assertTrue(bank.delete(key).join());
            guild.set(key, "短暂", Duration.ofMillis(80)).join();
            Thread.sleep(200);
            assertTrue(guild.get(key).join().isEmpty());
        }
    }

    private static int port(String backend) {
        return Integer.parseInt(System.getenv("HC_TEST_" + backend + "_PORT"));
    }
}
