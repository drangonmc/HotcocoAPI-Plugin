package cn.hotcoco.api.internal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** 密码通过标准输入传递，避免出现在进程参数或普通配置文件里。 */
final class LocalRedis extends LocalService {
    LocalRedis(Path directory, Settings.Embedded options) {
        super(directory, options, "redis", options.redisPort());
    }

    Settings.Redis connection() throws Exception {
        return new Settings.Redis(HOST, port, "", ensureRunning(), 0, false, 2, "hotcoco");
    }

    @Override void start(Path home, String secret) throws Exception {
        if (Files.exists(data) && !Files.isRegularFile(data.resolve("appendonlydir/appendonly.aof.manifest"))) {
            throw new IOException("Redis 数据不完整，请检查 appendonlydir 和备份");
        }
        NativeRuntime.privateDirectory(data);
        String config = """
                bind 127.0.0.1
                protected-mode yes
                port %d
                requirepass %s
                daemonize no
                dir ./data
                databases 1
                maxclients 16
                maxmemory %dmb
                maxmemory-policy noeviction
                save ""
                appendonly yes
                appendfsync everysec
                hz 5
                io-threads 1
                """.formatted(port, secret, options.redisMemoryMiB());
        launch(List.of(home.resolve("bin/redis-server").toString(), "-"), config);
    }
}
