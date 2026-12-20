package cn.hotcoco.api;

import cn.hotcoco.api.sql.SqlDatabase;
import cn.hotcoco.api.redis.RedisDatabase;

/** 一个插件持有一份，底层连接由 HotcocoAPI 统一管理。 */
public interface Databases {
    /** 服主指定的默认 SQL 数据库。故障时不会自动切换。 */
    SqlDatabase sql();

    SqlDatabase sqlite();
    SqlDatabase mysql();
    RedisDatabase redis();
}
