package cn.hotcoco.api.internal;

import cn.hotcoco.api.sql.RowMapper;
import cn.hotcoco.api.sql.SqlDatabase;
import cn.hotcoco.api.sql.Transaction;
import com.zaxxer.hikari.HikariDataSource;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

record ScopedSql(Namespace namespace, Dialect dialect, Backend<HikariDataSource> backend) implements SqlDatabase {
    @Override public boolean enabled() { return backend.enabled(); }

    @Override public String table(String name) {
        return namespace.table(name);
    }

    @Override public <T> CompletableFuture<T> transaction(Transaction<T> work) {
        return backend.submit(pool -> {
            try (var connection = pool.getConnection()) {
                connection.setAutoCommit(false);
                try {
                    T value = work.run(new JdbcSession(connection));
                    if (value instanceof java.util.concurrent.CompletionStage<?>) {
                        throw new IllegalArgumentException("事务内只能使用当前会话，不能返回异步任务");
                    }
                    connection.commit();
                    return value;
                } catch (Exception | Error failure) {
                    try {
                        connection.rollback();
                    } catch (Exception rollbackError) {
                        failure.addSuppressed(rollbackError);
                        pool.evictConnection(connection);
                    }
                    throw failure;
                }
                // 归还连接时由连接池恢复自动提交，不能在回滚失败后主动开启自动提交。
            }
        });
    }

    @Override public <T> CompletableFuture<List<T>> query(String sql, RowMapper<T> mapper, Object... values) {
        var args = values.clone();
        return backend.submit(pool -> {
            try (var connection = pool.getConnection()) {
                return new JdbcSession(connection).query(sql, mapper, args);
            }
        });
    }

    @Override public CompletableFuture<Integer> update(String sql, Object... values) {
        var args = values.clone();
        return backend.submit(pool -> {
            try (var connection = pool.getConnection()) {
                return new JdbcSession(connection).update(sql, args);
            }
        });
    }

    @Override public <T> CompletableFuture<Optional<T>> queryOne(String sql, RowMapper<T> mapper, Object... values) {
        var args = values.clone();
        return backend.submit(pool -> {
            try (var connection = pool.getConnection()) {
                return new JdbcSession(connection).queryOne(sql, mapper, args);
            }
        });
    }
}
