package cn.hotcoco.api.internal;

/** 这里只保存通过检查的配置。未开启的远程服务没有配置对象。 */
record Settings(boolean sqliteEnabled, boolean preferMysql, Mysql mysql, Redis redis,
                int queueCapacity, int timeoutMs, int shutdownSeconds, Embedded embedded) {
    Settings(boolean sqliteEnabled, boolean preferMysql, Mysql mysql, Redis redis,
             int queueCapacity, int timeoutMs, int shutdownSeconds) {
        this(sqliteEnabled, preferMysql, mysql, redis, queueCapacity, timeoutMs, shutdownSeconds, Embedded.OFF);
    }

    record Embedded(boolean mysql, boolean redis, int mysqlPort, int redisPort,
                    int mysqlBufferMiB, int redisMemoryMiB, int startupSeconds) {
        static final Embedded OFF = new Embedded(false, false, 13306, 16379, 32, 32, 120);
    }

    record Mysql(String host, int port, String database, String user, String password,
                 String sslMode, int connections) {
        @Override public String toString() { return "MySQL"; }
    }

    record Redis(String host, int port, String user, String password, int database,
                 boolean tls, int connections, String prefix) {
        @Override public String toString() { return "Redis"; }
    }
}
