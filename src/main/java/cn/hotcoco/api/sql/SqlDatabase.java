package cn.hotcoco.api.sql;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** 异步数据库操作。SQL 中的值用 ? 占位，表名用 table() 生成。 */
public interface SqlDatabase {
    enum Dialect { SQLITE, MYSQL }

    /** 当前连接使用的 SQL 方言。 */
    Dialect dialect();

    /** 表示配置已开启，能否写入仍应以每次操作的结果为准。 */
    boolean enabled();

    /** 生成当前插件专用的表名。逻辑名以小写英文字母开头，只含小写字母、数字和下划线。 */
    String table(String name);

    /** 新建表或修改记录，结果为受影响的行数。 */
    CompletableFuture<Integer> update(String sql, Object... values);

    /** 读取所有匹配行。较大的表请在 SQL 中分页。 */
    <T> CompletableFuture<List<T>> query(String sql, RowMapper<T> mapper, Object... values);

    /** 让一组增删改同时成功或回滚，不要在此执行建表等隐式提交的操作。 */
    <T> CompletableFuture<T> transaction(Transaction<T> work);

    /** 没有记录时返回空值，匹配多行时失败，防止误读。 */
    <T> CompletableFuture<Optional<T>> queryOne(String sql, RowMapper<T> mapper, Object... values);
}
