package cn.hotcoco.api.sql;

import java.sql.ResultSet;
import java.sql.SQLException;

/** 把当前行转换成一个非空的业务对象。不要移动游标或保存 ResultSet。 */
@FunctionalInterface
public interface RowMapper<T> {
    T read(ResultSet row) throws SQLException;
}
