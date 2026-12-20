package cn.hotcoco.api.internal;

import cn.hotcoco.api.sql.RowMapper;
import cn.hotcoco.api.sql.SqlSession;
import java.util.ArrayList;
import java.util.List;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

final class JdbcSession implements SqlSession {
    private final Thread owner = Thread.currentThread();
    private final Connection connection;

    JdbcSession(Connection connection) {
        this.connection = connection;
    }

    @Override public int update(String sql, Object... values) throws SQLException {
        try (var statement = prepare(sql, values)) {
            return statement.executeUpdate();
        }
    }

    @Override public <T> List<T> query(String sql, RowMapper<T> mapper, Object... values) throws SQLException {
        var result = new ArrayList<T>();
        try (var statement = prepare(sql, values); var rows = statement.executeQuery()) {
            while (rows.next()) result.add(Objects.requireNonNull(mapper.read(rows), "映射结果不能为空"));
        }
        return List.copyOf(result);
    }

    @Override public <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... values) throws SQLException {
        try (var statement = prepare(sql, values); var rows = statement.executeQuery()) {
            if (!rows.next()) return Optional.empty();
            T value = Objects.requireNonNull(mapper.read(rows), "映射结果不能为空");
            if (rows.next()) throw new SQLException("queryOne 匹配多条记录");
            return Optional.of(value);
        }
    }

    private PreparedStatement prepare(String sql, Object[] values) throws SQLException {
        if (owner != Thread.currentThread() || connection.isClosed()) {
            throw new SQLException("请只在当前事务回调内使用会话");
        }
        var statement = connection.prepareStatement(sql);
        try {
            for (int i = 0; i < values.length; i++) {
                statement.setObject(i + 1, values[i]);
            }
            return statement;
        } catch (SQLException | RuntimeException error) {
            statement.close();
            throw error;
        }
    }
}
