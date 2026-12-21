# HotcocoAPI 0.2.0

为 Hotcoco 生态提供统一的数据库服务和 `/hotcoco` 指令入口。适用 Minecraft Java 版 26.3、Lophine、Java 25。内置 MySQL 与 Redis 仅支持 Linux x86_64（AMD64），在 Debian 12 的隔离环境中实测。

## 新服怎么装

1. 用普通 Linux 用户开服。确保插件目录能写入、能运行程序，面板允许启动子进程。安装包面向采用 glibc 2.34 或更高版本、具备常规 C++ 运行库的系统。未适配 Alpine 的 musl 环境、ARM 或 Windows 内置服务。
2. 停服，将 **`HotcocoAPI-0.2.0.jar`** 放进 `plugins` 目录。带 `-sdk` 或 `-smoke` 的文件不用装。启动后会在后台解包并初始化两个数据库，不需要用系统包管理器安装，也不需要运行 Docker。HotcocoAPI 不会在开服时联网下载数据库。
3. 在控制台输入 `hotcoco api status`。初次建库需要一些时间，等 SQLite、MySQL、Redis 均显示连接正常，再开放依赖这些数据库的玩法。游戏内输入指令需在开头加 `/`。

默认 SQL 库仍是 **SQLite**。需要 MySQL 的插件可以直接选用它。新服希望接入插件默认使用 MySQL 时，在写入业务数据前，把 `plugins/HotcocoAPI/config.yml` 顶部的 `default-sql` 改为 `mysql` 并完整重启。

## 旧服从 0.1.0 升级

先完整停服并备份，替换旧插件文件，保留原来的 `plugins/HotcocoAPI` 文件夹。不要同时放两个版本。旧配置中缺少 `embedded` 时，两个内置服务都保持关闭，原来的 SQLite 或外部连接继续使用。

要在已有配置上启用，请把下面的整段加到文件末尾，第一行顶格。需要哪项就将它设为 `true`，另一项可以填 `false`。同一项启用内置服务前，必须把对应外部服务的 `enabled` 改为 `false`，避免选错数据。请勿重复添加同名段落。完整重启后生效。

```yaml
embedded:
  mysql: true
  redis: true
  mysql-port: 13306
  redis-port: 16379
  mysql-buffer-mib: 32
  redis-memory-mib: 32
  startup-seconds: 120
```

**更换数据库不会迁移数据。** 已有余额、背包、公会等记录的服务器，应保留原来的默认库和连接，另外安排业务数据迁移，核对完成后再切换。想继续使用外部 MySQL 或 Redis 时，保留原连接信息，关闭相应的内置开关。所有接入插件共用同一套配置。没有接入的插件维持原样。

## 常用指令

| 指令 | 作用 |
| --- | --- |
| `/hotcoco` 或 `/hotcoco help` | 列出当前有权限使用的功能 |
| `/hotcoco api status` | 查看最近一次连接检查、排队数量、失败和拒绝次数、内置进程状态与端口 |
| `/hotcoco api check` | 立即发起后台检查，稍后再看状态 |

管理功能需要 `hotcocoapi.admin`，默认给 OP。根指令面向所有人，各插件可以给自己的功能单独指定权限。帮助和 Tab 补全会过滤不可用功能。旧的 `/hotcocoapi` 已移除，记得更新面板计划任务与菜单按钮。

## 哪些设置影响开销

| 服务 | 默认设置 | 适用场景 |
| --- | --- | --- |
| SQLite | 一个写入通道，文件为 `hotcoco.db` | 单服小规模存储 |
| 内置 MySQL 8.4.13.1 | 本机 13306，最多 3 条业务连接，32 MiB 数据缓存 | 多个业务插件共用持久数据 |
| 内置 Redis 7.2.17 | 本机 16379，最多 2 条业务连接，32 MiB 内存阈值 | 缓存、冷却和计数 |

两项内置服务都是独立进程，消耗的内存在 Java 堆之外。**两个 32 MiB 都不是进程总内存上限。** 面板内存较紧时，给游戏服和系统预留空间，关闭没有用到的服务最省内存。MySQL 缓存允许 16 到 4096 MiB，Redis 阈值允许 4 到 4096 MiB。调大前先查看面板用量，Redis 写满会拒绝增加内存的请求，不自动淘汰旧键。

内置 MySQL 关闭了二进制日志、性能统计和额外的 X 协议端口，保留事务提交时的磁盘同步。请另外安排备份，不可依靠它做基于二进制日志的时间点恢复。Redis 采用每秒同步一次的追加日志。正常停服会保存，突然断电仍可能丢失最后一段写入，重要资产应保存在 SQL 库并保留流水。

## 备份、排查和恢复

- 内置服务只监听 `127.0.0.1`，不用向公网开放端口。密码自动生成，保存在各自的 `access.key` 中。请勿公开该文件或真实配置。不要让多个服共用同一份数据目录。跨服共用数据请使用已有外部服务。
- 完整停服后备份整个 `plugins/HotcocoAPI`，包括 `embedded/mysql`、`embedded/redis` 里面的 `data` 与 `access.key`。恢复时要成套恢复。遇到缺文件的提示，先检查挂载和备份，再重启。
- 如果状态显示端口占用，先确认其他实例是否仍在运行。可以改用空闲端口，无需修改调用插件。HotcocoAPI 不会接管或停止占用端口的其他服务。
- 启动失败时查看 `embedded/mysql/server.log` 或 `embedded/redis/server.log`。若首次建库被中断，保留 `initializing` 和日志排查。避免直接删除数据目录。如果面板限制子进程、目录带有禁止执行的设置，或使用 root 运行，内置服务会无法启动。
- 每 30 秒检查连接。服务意外退出后，后续请求或检查会尝试重新启动，启动失败后至少等待 30 秒再试。失败的业务写入不会自动重放。若提示写入结果未知，核对流水再处理。
- 仅运行 SQLite 或接入外部服务时，两项 `embedded` 均可关闭。外部服务的主机、密码、证书和连接数请参考[中文默认配置](src/main/resources/config.yml)。

## 开发和验收

[开发接入](docs/开发接入.md) · [验收记录](docs/验收记录.md) · [原生程序来源](docs/Linux运行包.md) · [Lophine 实测版本](https://github.com/LophineLabs/Lophine/releases/tag/26.3-767e1d7b)
