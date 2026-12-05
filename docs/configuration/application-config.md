# 应用配置文件约定

2026-12-05 调整：主配置只保留环境选择，运行配置完整下放到环境文件。

| 文件 | 职责 |
| --- | --- |
| `src/main/resources/application.yml` | 仅通过 `spring.profiles.active: @spring.active@` 选择环境 |
| `src/main/resources/application-local.yml` | 本地环境完整配置，包括公共配置与本地覆盖值 |
| `src/main/resources/application-prod.yml` | 生产环境完整配置，包括公共配置与生产覆盖值 |

端口、Spring、Redis、Quartz、邮件、鉴权忽略地址、接口文档、MyBatis、Hpwtop、AutoTable、Leaf 等配置均由所选环境文件提供。以后修改两环境通用配置时，需要同步修改两个环境文件。

Maven 默认 profile 为 `local`；使用 `-Pprod` 选择生产构建。部署时也可通过 `SPRING_PROFILES_ACTIVE` 或 `--spring.profiles.active` 指定运行环境。

两份环境配置均保留 `spring.config.import: optional:file:./application-secrets.yml`，支持从运行工作目录导入可选的本地密钥配置。原有环境变量占位符继续保留；导入文件中的同名配置可覆盖当前环境文件中的值。

此次仅整理配置文件，不调整各环境已有的数据库类型、连接配置、初始化开关和日志级别。生产环境仍沿用此前的 MySQL 配置；本地仍使用 PostgreSQL。

按用户约定，本次不运行测试、构建、类型检查或启动/重启服务，由用户手动验收。
