package cn.hotcoco.api.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class LifecycleTest {
    @TempDir Path directory;

    @Test
    void fullQueueRejectsNewWorkAndShutdownFinishesAcceptedWrites() throws Exception {
        var settings = new Settings(true, false, null, null, 1, 3000, 5);
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var hub = new DatabaseHub(directory, settings);
        var db = hub.open("Guild").sql();
        String table = db.table("events");
        db.update("CREATE TABLE " + table + "(n INTEGER)").join();
        try {
            var first = db.transaction(tx -> {
                entered.countDown();
                if (!release.await(5, TimeUnit.SECONDS)) throw new TimeoutException();
                return tx.update("INSERT INTO " + table + " VALUES (1)");
            });
            assertTrue(entered.await(3, TimeUnit.SECONDS));
            var queued = db.update("INSERT INTO " + table + " VALUES (2)");
            var overflow = db.update("INSERT INTO " + table + " VALUES (3)");
            assertTrue(overflow.isCompletedExceptionally());
            assertInstanceOf(RejectedExecutionException.class, assertThrows(CompletionException.class, overflow::join).getCause());
            release.countDown();
            hub.close();
            assertEquals(1, first.join());
            assertEquals(1, queued.join());
            assertTrue(db.update("DELETE FROM " + table).isCompletedExceptionally());
        } finally {
            release.countDown();
            hub.close();
        }
        try (var next = DatabaseHub.local(directory)) {
            var restored = next.open("Guild").sql();
            assertEquals(List.of(1, 2), restored.query("SELECT n FROM " + table + " ORDER BY n", r -> r.getInt(1)).join());
        }
    }

    @Test
    void deadlineFailsQueuedWorkAndReportsRunningWriteAsUncertain() throws Exception {
        var settings = new Settings(true, false, null, null, 8, 2000, 1);
        var hub = new DatabaseHub(directory, settings);
        var db = hub.open("Guild").sql();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try {
            var first = db.transaction(tx -> {
                entered.countDown();
                release.await(10, TimeUnit.SECONDS);
                return 1;
            });
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            var pending = db.update("CREATE TABLE should_not_run(id INT)");
            assertTimeout(Duration.ofSeconds(3), () -> assertThrows(IllegalStateException.class, hub::close));
            assertTrue(first.isCompletedExceptionally());
            assertTrue(pending.isCompletedExceptionally());
        } finally {
            release.countDown();
            // 第一次 close 已超时，等后台连接真正关闭后再让 JUnit 删除临时目录。
            hub.close();
        }
    }

    @Test
    void parallelSubmissionsNeverRunOnTheCallingThreadOrLoseWrites() throws Exception {
        try (var hub = DatabaseHub.local(directory)) {
            var db = hub.open("Economy").sql();
            var table = db.table("coins");
            db.update("CREATE TABLE " + table + "(balance INT)").join();
            db.update("INSERT INTO " + table + " VALUES(0)").join();
            var caller = Thread.currentThread();
            assertNotSame(caller, db.transaction(tx -> Thread.currentThread()).join());
            try (var executor = Executors.newFixedThreadPool(8)) {
                var tasks = java.util.stream.IntStream.range(0, 300)
                        .mapToObj(i -> CompletableFuture.runAsync(() ->
                                db.update("UPDATE " + table + " SET balance=balance+1").join(), executor))
                        .toArray(CompletableFuture[]::new);
                CompletableFuture.allOf(tasks).get(20, TimeUnit.SECONDS);
            }
            assertEquals(300, db.queryOne("SELECT balance FROM " + table, r -> r.getInt(1)).join().orElseThrow());
        }
    }
}
