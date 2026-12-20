package cn.hotcoco.api.redis;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Redis 字符串操作。键自动加上服务器配置的前缀和插件名。 */
public interface RedisDatabase {
    /** 可用来决定是否启用可选缓存。它不保证网络始终可达。 */
    boolean enabled();

    CompletableFuture<Optional<String>> get(String key);
    CompletableFuture<Void> set(String key, String value);
    CompletableFuture<Void> set(String key, String value, Duration ttl);

    /** 仅当键不存在时写入并设置有效期，整个过程是一次原子操作。 */
    CompletableFuture<Boolean> setIfAbsent(String key, String value, Duration ttl);

    CompletableFuture<Boolean> delete(String key);
    CompletableFuture<Long> increment(String key, long delta);
}
