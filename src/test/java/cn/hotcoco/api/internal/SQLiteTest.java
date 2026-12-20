package cn.hotcoco.api.internal;

import cn.hotcoco.api.sql.SqlDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class SQLiteTest {
    @TempDir Path directory;

    @Test
    void twoPluginsCanReuseOneFileAndKeepTheirDataAfterRestart() throws Exception {
        try (var hub = DatabaseHub.local(directory)) {
            var guild = hub.open("HotcocoGuild").sqlite();
            var mail = hub.open("HotcocoMail").sqlite();
            save(guild, "小熊'的公会");
            save(mail, "待领取 📬");
        }
        try (var hub = DatabaseHub.local(directory)) {
            assertEquals("小熊'的公会", read(hub.open("HotcocoGuild").sql()));
            assertEquals("待领取 📬", read(hub.open("HotcocoMail").sql()));
        }
    }

    @Test
    void failedTransferRollsBackAndDoesNotPoisonNextRequest() throws Exception {
        try (var hub = DatabaseHub.local(directory)) {
            var db = hub.open("Economy").sql();
            String table = db.table("accounts");
            db.update("CREATE TABLE " + table + " (id INT PRIMARY KEY, coins INT)").join();
            db.update("INSERT INTO " + table + " VALUES (1, 20), (2, 5)").join();
            var failure = db.transaction(tx -> {
                tx.update("UPDATE " + table + " SET coins = coins - 15 WHERE id = 1");
                return tx.update("INSERT INTO " + table + " VALUES (2, 15)");
            });
            assertThrows(java.util.concurrent.CompletionException.class, failure::join);
            String balances = "SELECT coins FROM " + table + " ORDER BY id";
            assertEquals(java.util.List.of(20, 5), db.query(balances, row -> row.getInt(1)).join());
            db.transaction(tx -> {
                tx.update("UPDATE " + table + " SET coins = coins - 15 WHERE id = 1");
                return tx.update("UPDATE " + table + " SET coins = coins + 15 WHERE id = 2");
            }).join();
            assertEquals(java.util.List.of(5, 20), db.query(balances, row -> row.getInt(1)).join());
        }
    }

    private static void save(SqlDatabase db, String name) throws Exception {
        String table = db.table("players");
        db.update("CREATE TABLE " + table + " (name TEXT)").get(10, TimeUnit.SECONDS);
        db.update("INSERT INTO " + table + " VALUES (?)", name).get(10, TimeUnit.SECONDS);
    }

    private static String read(SqlDatabase db) throws Exception {
        return db.queryOne("SELECT name FROM " + db.table("players"), row -> row.getString(1))
                .get(10, TimeUnit.SECONDS).orElseThrow();
    }
}
