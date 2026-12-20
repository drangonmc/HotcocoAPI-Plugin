package cn.hotcoco.api.sql;

/** 返回后提交，抛出异常时回滚。回调内不要再提交异步请求并等待。 */
@FunctionalInterface
public interface Transaction<T> {
    T run(SqlSession session) throws Exception;
}
