package cn.hotcoco.api.internal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;

/** 初始化仅对新目录执行，失败时保留已有数据，绝不清库。 */
final class LocalMysql extends LocalService {
    LocalMysql(Path directory, Settings.Embedded options) {
        super(directory, options, "mysql", options.mysqlPort());
    }

    Settings.Mysql connection() throws Exception {
        return new Settings.Mysql(HOST, port, "hotcoco", "hotcoco", ensureRunning(), "REQUIRED", 3);
    }

    @Override void start(Path home, String secret) throws Exception {
        if (!Files.exists(data, NOFOLLOW_LINKS)) initialize(home, secret);
        if (!Files.isDirectory(data, NOFOLLOW_LINKS) || !Files.isRegularFile(data.resolve("auto.cnf"))) {
            throw new IOException("MySQL 数据不完整，请检查备份和数据目录");
        }
        launch(arguments(home, data), "");
    }

    private void initialize(Path home, String secret) throws Exception {
        Path fresh = work.resolve("initializing");
        if (Files.exists(fresh, NOFOLLOW_LINKS)) {
            throw new IOException("上次初始化中断，请检查 embedded/mysql/initializing 和 server.log");
        }
        NativeRuntime.privateDirectory(fresh);
        var sql = work.resolve("init.sql");
        writePrivate(sql, """
                ALTER USER 'root'@'localhost' IDENTIFIED BY '%s' ACCOUNT LOCK;
                CREATE DATABASE hotcoco CHARACTER SET utf8mb4;
                CREATE USER 'hotcoco'@'127.0.0.1' IDENTIFIED BY '%s';
                GRANT ALL ON hotcoco.* TO 'hotcoco'@'127.0.0.1';
                """.formatted(randomSecret(), secret));
        try {
            var args = arguments(home, fresh);
            args.add("--initialize");
            args.add("--skip-networking");
            args.add("--init-file=" + sql);
            var init = launch(args, "");
            if (!init.waitFor(options.startupSeconds(), TimeUnit.SECONDS) || init.exitValue() != 0
                    || !Files.isDirectory(fresh.resolve("hotcoco"))) {
                throw new IOException("MySQL 初始化失败，请检查 embedded/mysql/server.log");
            }
            Files.move(fresh, data, ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(sql);
        }
    }

    private ArrayList<String> arguments(Path home, Path directory) {
        return new ArrayList<>(List.of(home.resolve("bin/mysqld").toString(), "--no-defaults",
                "--basedir=" + home, "--datadir=" + directory, "--lc-messages-dir=" + home.resolve("share"),
                "--socket=" + work.resolve("db.sock"), "--pid-file=" + work.resolve("server.pid"),
                "--bind-address=" + HOST, "--port=" + port, "--mysqlx=OFF", "--skip-name-resolve",
                "--secure-file-priv=NULL", "--local-infile=OFF", "--require-secure-transport=ON",
                "--performance-schema=OFF", "--skip-log-bin", "--max-connections=10", "--open-files-limit=1024",
                "--table-open-cache=128", "--table-definition-cache=400", "--key-buffer-size=512K",
                "--innodb-buffer-pool-size=" + options.mysqlBufferMiB() + "M",
                "--innodb-redo-log-capacity=16M", "--innodb-log-buffer-size=4M",
                "--innodb-read-io-threads=1", "--innodb-write-io-threads=1",
                "--innodb-flush-method=fsync", "--innodb-flush-log-at-trx-commit=1"));
    }
}
