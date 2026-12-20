package cn.hotcoco.api.sql;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** 只在 transaction 的回调内有效，所有语句使用同一条连接、按顺序执行。 */
public interface SqlSession {
    int update(String sql, Object... values) throws SQLException;
    <T> List<T> query(String sql, RowMapper<T> mapper, Object... values) throws SQLException;
    <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... values) throws SQLException;
}
