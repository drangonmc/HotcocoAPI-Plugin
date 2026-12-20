package cn.hotcoco.api.internal;

import cn.hotcoco.api.redis.RedisDatabase;
import redis.clients.jedis.RedisClient;
import redis.clients.jedis.params.SetParams;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

record ScopedRedis(String prefix, Backend<RedisClient> backend) implements RedisDatabase {
    @Override public boolean enabled() { return backend.enabled(); }

    private String scoped(String key) {
        if (key.isBlank()) throw new IllegalArgumentException("Redis 键不能为空");
        return prefix + key;
    }

    private static long millis(Duration ttl) {
        long value = ttl.toMillis();
        if (value < 1) throw new IllegalArgumentException("有效期至少为 1 毫秒");
        return value;
    }

    @Override public CompletableFuture<Optional<String>> get(String key) {
        return backend.submit(redis -> Optional.ofNullable(redis.get(scoped(key))));
    }

    @Override public CompletableFuture<Void> set(String key, String value) {
        return write(key, value, SetParams.setParams());
    }

    @Override public CompletableFuture<Void> set(String key, String value, Duration ttl) {
        return write(key, value, SetParams.setParams().px(millis(ttl)));
    }

    private CompletableFuture<Void> write(String key, String value, SetParams params) {
        Objects.requireNonNull(value);
        return backend.submit(redis -> {
            if (!"OK".equals(redis.set(scoped(key), value, params))) {
                throw new IllegalStateException("Redis 未确认写入");
            }
            return null;
        });
    }

    @Override public CompletableFuture<Boolean> setIfAbsent(String key, String value, Duration ttl) {
        var params = SetParams.setParams().nx().px(millis(ttl));
        Objects.requireNonNull(value);
        return backend.submit(redis -> "OK".equals(redis.set(scoped(key), value, params)));
    }

    @Override public CompletableFuture<Boolean> delete(String key) {
        return backend.submit(redis -> redis.del(scoped(key)) > 0);
    }

    @Override public CompletableFuture<Long> increment(String key, long delta) {
        return backend.submit(redis -> redis.incrBy(scoped(key), delta));
    }
}
