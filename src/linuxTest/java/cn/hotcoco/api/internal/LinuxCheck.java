package cn.hotcoco.api.internal;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/** 仅在隔离的 Linux 机器上用交付的插件包执行，所有数据进入一个新的临时目录。 */
public final class LinuxCheck {
    private static final Logger LOG = Logger.getLogger("LinuxCheck");

    public static void main(String[] arguments) throws Exception {
        String config;
        try (var input = LinuxCheck.class.getResourceAsStream("/config.yml")) {
            config = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        var options = Configuration.read(config, Map.of());
        var directory = Files.createTempDirectory("Hotcoco data ");
        System.out.println("TEST_DIRECTORY=" + directory);
        try (var hub = new DatabaseHub(directory, options)) {
            hub.check(LOG);
            var db = hub.open("Economy");
            var cache = db.redis().set("hello", "可可", Duration.ofMinutes(20));
            var sql = db.mysql();
            String table = sql.table("wallet");
            var create = sql.update("CREATE TABLE " + table + " (id INT PRIMARY KEY, coins INT NOT NULL)");
            require(db.sql().queryOne("SELECT 1", r -> r.getInt(1)).get(30, TimeUnit.SECONDS).isPresent());
            System.out.println("PASS SQLite during startup");
            cache.get(120, TimeUnit.SECONDS);
            System.out.println("PASS Redis write");
            create.get(180, TimeUnit.SECONDS);
            sql.update("INSERT INTO " + table + " VALUES(1, 42)").join();
            try {
                sql.transaction(tx -> {
                    tx.update("DELETE FROM " + table);
                    throw new IllegalStateException("rollback");
                }).join();
                throw new AssertionError("rollback missing");
            } catch (CompletionException expected) {
                require("rollback".equals(expected.getCause().getMessage()));
            }
            System.out.println("PASS MySQL write and rollback");
            verifyExternalClients(directory, options, table);
            require(db.redis().get("hello").join().isPresent());
            require(db.mysql().queryOne("SELECT 1", r -> 1).join().isPresent());
            System.out.println("PASS existing external clients can disconnect independently");
            hub.status().forEach(System.out::println);
            printMemory();
        }
        require(!listening(options.embedded().mysqlPort()) && !listening(options.embedded().redisPort()));
        System.out.println("PASS both services stopped");
        var defaults = Configuration.read(config.replace("default-sql: sqlite", "default-sql: mysql"), Map.of());
        try (var hub = new DatabaseHub(directory, defaults)) {
            hub.check(LOG);
            var db = hub.open("Economy");
            String table = db.sql().table("wallet");
            require(db.sql().queryOne("SELECT coins FROM " + table, r -> r.getInt(1)).join().orElseThrow() == 42);
            require(db.redis().get("hello").join().orElseThrow().equals("可可"));
            System.out.println("PASS persisted and default switched");
            printMemory();
        }
        try (var occupied = new ServerSocket(options.embedded().redisPort(), 4, InetAddress.getByName("127.0.0.1"));
             var hub = new DatabaseHub(directory, options)) {
            var db = hub.open("Economy");
            try {
                db.redis().get("hello").get(15, TimeUnit.SECONDS);
                throw new AssertionError("unexpected connection");
            } catch (java.util.concurrent.ExecutionException expected) {
                require(expected.getCause().getMessage().contains("端口"));
            }
            require(occupied.isBound() && !occupied.isClosed());
            require(db.sqlite().queryOne("SELECT 1", r -> r.getInt(1)).join().isPresent());
        }
        System.out.println("PASS port collision");
        Path redis = directory.resolve("embedded/redis");
        Files.move(redis.resolve("access.key"), redis.resolve("access.key.bak"));
        try (var hub = new DatabaseHub(directory, options)) {
            expectFailure(hub.open("Economy").redis().get("hello"), "access.key");
            require(Files.notExists(redis.resolve("access.key")));
        }
        System.out.println("PASS missing key rejected");
        Files.move(redis.resolve("access.key.bak"), redis.resolve("access.key"));
        Files.move(redis.resolve("data"), redis.resolve("data.bak"));
        try (var hub = new DatabaseHub(directory, options)) {
            expectFailure(hub.open("Economy").redis().get("hello"), "数据目录");
            require(Files.notExists(redis.resolve("data")));
        }
        System.out.println("PASS missing data rejected");
        System.out.println("LINUX CHECK PASS");
    }

    private static void expectFailure(java.util.concurrent.CompletableFuture<?> task, String reason) {
        try {
            task.join();
            throw new AssertionError("unexpected success");
        } catch (CompletionException expected) {
            require(expected.getCause().getMessage().contains(reason));
        }
    }

    private static void verifyExternalClients(Path directory, Settings settings, String table) throws Exception {
        var embedded = settings.embedded();
        var mysql = new Settings.Mysql("127.0.0.1", embedded.mysqlPort(), "hotcoco", "hotcoco",
                Files.readString(directory.resolve("embedded/mysql/access.key")), "REQUIRED", 1);
        var redis = new Settings.Redis("127.0.0.1", embedded.redisPort(), "",
                Files.readString(directory.resolve("embedded/redis/access.key")), 0, false, 1, "hotcoco");
        try (var external = new DatabaseHub(directory, new Settings(false, true, mysql, redis, 16, 5000, 15))) {
            var client = external.open("Economy");
            require(client.sql().queryOne("SELECT coins FROM " + table, r -> r.getInt(1)).join().orElseThrow() == 42);
            require(client.redis().get("hello").join().orElseThrow().equals("可可"));
        }
    }

    private static boolean listening(int port) {
        try (var socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 500);
            return true;
        } catch (java.io.IOException refused) {
            return false;
        }
    }

    private static void printMemory() throws Exception {
        for (var child : ProcessHandle.current().children().toList()) {
            var path = Path.of("/proc", Long.toString(child.pid()), "status");
            for (String line : Files.readAllLines(path)) {
                if (line.startsWith("Name:") || line.startsWith("VmRSS:") || line.startsWith("Threads:")) {
                    System.out.println(line);
                }
            }
        }
    }

    private static void require(boolean value) {
        if (!value) throw new AssertionError();
    }
}
