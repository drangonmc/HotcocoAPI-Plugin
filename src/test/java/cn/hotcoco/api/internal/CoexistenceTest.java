package cn.hotcoco.api.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.*;

class CoexistenceTest {
    @TempDir Path directory;

    @Test
    void openingSqliteDoesNotChangeOtherPluginsJdbcTimeout() {
        int original = DriverManager.getLoginTimeout();
        try {
            DriverManager.setLoginTimeout(23);
            try (var hub = DatabaseHub.local(directory)) {
                var db = hub.open("Guild").sqlite();
                assertEquals(1, db.queryOne("PRAGMA foreign_keys", r -> r.getInt(1)).join().orElseThrow());
                assertEquals("wal", db.queryOne("PRAGMA journal_mode", r -> r.getString(1)).join().orElseThrow());
                assertEquals(23, DriverManager.getLoginTimeout());
            }
        } finally {
            DriverManager.setLoginTimeout(original);
        }
    }

    @Test
    void oneRowQueryNeverSilentlyChoosesOneOfSeveralResults() {
        try (var hub = DatabaseHub.local(directory)) {
            var db = hub.open("Guild").sql();
            assertTrue(db.queryOne("SELECT 1 WHERE 0 = 1", r -> 1).join().isEmpty());
            var multiple = db.queryOne("SELECT 1 UNION ALL SELECT 2", r -> r.getInt(1));
            assertThrows(CompletionException.class, multiple::join);
        }
    }

    @Test
    void readableTableNamesStayDistinctForSimilarOrLongPluginNames() {
        try (var hub = DatabaseHub.local(directory)) {
            var guild = hub.open("HotcocoGuild").sql();
            assertTrue(guild.table("users").startsWith("hc_hotcocoguild_"));
            assertNotEquals(hub.open("My-Plugin").sql().table("users"), hub.open("My_Plugin").sql().table("users"));
            assertTrue(hub.open("AnUnusuallyLongPluginNameForTheMailSystem")
                    .sql().table("pending_mail").length() <= 64);
            assertThrows(IllegalArgumentException.class, () -> guild.table("bad name"));
        }
    }
}
