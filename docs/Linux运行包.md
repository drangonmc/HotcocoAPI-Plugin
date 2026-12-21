# Linux 运行包和构建

## 服主需要知道的事

0.2.0 的主插件包含两个 Linux x86_64 程序。它们以启动游戏服的同一普通用户身份运行，数据分别保存在 `plugins/HotcocoAPI/embedded/mysql` 和 `plugins/HotcocoAPI/embedded/redis`。插件不会注册系统服务、改动系统内存设置或调用系统自带的数据库程序。

内置服务需要 Linux x86_64、glibc 2.34 及以上、系统动态加载器、常规 C++ 运行库和可访问的 `/proc`。目前在 Debian 12 x86_64 上验证。服务器面板还应允许执行本地文件、建立子进程、监听回环地址。若端口已占用，另选两个 1024 到 65535 之间的不同端口。

每个服务的目录中包含以下内容。

| 文件或目录 | 用途 |
| --- | --- |
| `data/` | 实际数据库，停服后备份 |
| `access.key` | 自动生成的本机连接密码，仅限所属用户读取或写入，须和数据一同备份 |
| `runtime-…/` | 按运行文件清单区分版本，含程序、运行库、原发行声明 |
| `server.log` | 当前数据库的启动、运行和停服日志，可能包含敏感信息，请勿直接公开 |
| `owner.lock` | 文件锁，避免两个实例同时管理一份数据 |
| `initializing/` | 仅在 MySQL 首次建库期间使用，成功后成为 `data/` |

内置 MySQL 使用单独的 `hotcoco` 业务库与仅限本机的 `hotcoco` 用户，初始化阶段锁定 root 数据库账号。连接要求加密，本地使用自动生成的证书，未做外部证书链身份验证。Redis 使用本机密码连接，仅使用第 0 号库。机器上有其他不受信任的应用时请使用独立操作系统账号隔离。能以开服账号访问文件的插件也有机会读取密码。

程序解包后会核对文件摘要。校验失败时先停服并备份，重新核实安装包来源，再将受影响的 `runtime-…` 目录移到备份处，开服可重新释放程序。保留 `data`、`access.key` 和整个原目录备份。遇到未完成的 `initializing`、文件丢失或无法识别的数据，请先检查磁盘、权限和挂载，恢复成套备份。若首次尝试建库就中断，并且确认从未投入使用，可在停服后把整个受影响的服务目录移到独立备份处，再次启动会新建一份库。

## 开发者如何重建

[构建清单](../tools/linux-packages.json) 固定来源和 SHA-256。[构建脚本](../tools/linux_runtime.py) 只使用 Python 标准库。Gradle 构建时将下载的文件缓存在 `.gradle/downloads`，通过 `HOTCOCO_DOWNLOADS` 也能指定装有同名原始文件的缓存目录。若上游把某个版本归档，请从发行方归档取得同名包并核对摘要。

- [MySQL Community Server](https://dev.mysql.com/downloads/mysql/8.4.html) 8.4.13.1 的官方通用最小包提供 mysqld、运行库、字符集、英文错误说明、ICU 数据和 reference cache 组件。保留原包的 `LICENSE` 和 `README`。上游[通用二进制安装说明](https://dev.mysql.com/doc/refman/8.4/en/binary-installation.html)及[首次建库说明](https://dev.mysql.com/doc/refman/8.4/en/data-directory-initialization.html)可供核对。
- [Redis 官方 Debian 仓库](https://packages.redis.io/deb/) 的 7.2.17 包由 `redis-server` 和 `redis-tools` 组成。脚本核对官方符号链接，按 `redis-server` 文件名保存其指向的程序。原始声明位于 Redis 运行包的 `licenses/redis-tools.txt`。
- [Debian 12](https://deb.debian.org/debian/) 提供 libaio、libnuma、libsystemd、OpenSSL 等依赖，各自保留版权说明。服务使用私有运行库路径，无需将动态库复制进系统目录。
- 每个运行包生成独立清单与 ZIP，作为 `native/linux-x64/` 资源写入主插件。SDK 不包含程序、连接池或插件入口。Git 仓库仅保存重建脚本、清单、源码和说明。

上游源码可从 [MySQL 下载归档](https://downloads.mysql.com/archives/community/)、[Redis 7.2.17](https://github.com/redis/redis/tree/7.2.17) 和 [Debian 源码归档](https://sources.debian.org/) 查询。此次安装包留在本地。如计划自行对外分发，请先核对各组件的许可、对应源码和声明要求。
