# tql-store-admin

Spring Boot 3.2、Spring Cloud 2023 与 Spring Cloud Alibaba 组成的多服务 Maven 工程，JDK 版本为 17。

开发前必须阅读全仓 `AGENTS.md`、`docs/PROJECT_GUIDE.md` 和 [`docs/development/backend-development-standard.md`](../docs/development/backend-development-standard.md)。后者是后端分层、API、SaaS、安全、数据库、日志与测试的统一开发约束。

## 初始化数据库

确认本机或本环境的 MySQL 8 和 Redis 已启动，然后按下面方式初始化：

```powershell
$env:MYSQL_HOST     = "127.0.0.1"      # 本机或本环境数据库地址
$env:MYSQL_PORT     = "3306"
$env:MYSQL_USER     = "root"
$env:MYSQL_PASSWORD = "<你的密码>"      # 不要提交真实密码

mysql --host=$env:MYSQL_HOST --port=$env:MYSQL_PORT --user=$env:MYSQL_USER --password=$env:MYSQL_PASSWORD `
  --default-character-set=utf8mb4 --execute="source <仓库路径>/tql-store-admin/sql/init/tql_store_saas.sql"
```

脚本会创建 `tql_store_saas` 数据库、基础用户、菜单及内容演示数据，可重复执行。

已有环境的增量升级按 `sql/migration/` 中版本号顺序，逐个执行尚未执行的迁移文件（每个文件用上面的 `source` 方式运行一次）：

```powershell
Get-ChildItem sql\migration\*.sql | Sort-Object Name | ForEach-Object {
  mysql --host=$env:MYSQL_HOST --port=$env:MYSQL_PORT --user=$env:MYSQL_USER --password=$env:MYSQL_PASSWORD `
    --default-character-set=utf8mb4 --execute="source <仓库路径>/$($_.Name)"
}
```

注意事项：

- 迁移版本号必须唯一且递增；已执行迁移不可改名、改内容或复用版本号。历史重复版本已在 2026-08-13 重编号为 `V048`/`V049`/`V050`（见 `docs/PROJECT_GUIDE.md`）。
- 各服务 `application.yml` 默认连接共享开发库 `117.72.61.52`，可通过 `MYSQL_HOST`/`MYSQL_PORT`/`MYSQL_DATABASE`/`MYSQL_USER`/`MYSQL_PASSWORD` 和 `REDIS_PASSWORD` 环境变量覆盖；本地开发请覆盖为本地库，不要把共享库默认值当作最终配置。
- 第三方同步模块联调需要启动集成服务，并在修改网关路由后重新启动网关。

所有建表 SQL 必须为每张表和每个字段提供完整中文注释。Windows 环境不要使用 `Get-Content ... | mysql` 执行中文 SQL，必须使用上面的 MySQL `source` 方式，并始终指定 `--default-character-set=utf8mb4`，否则中文注释可能被转换为问号。

建表或迁移完成后，执行 `sql/check/validate_database_comments.sql` 验收；`invalid_table_comments` 和 `invalid_column_comments` 必须都为 `0`。

## IDEA 启动

1. 使用 IDEA 打开本目录并导入根 `pom.xml`，Project SDK 选择 JDK 17。
2. 确认 MySQL、Redis 已运行。当前开发配置默认关闭 Nacos 服务发现；本机启动 Nacos 后可设置环境变量 `NACOS_DISCOVERY_ENABLED=true`。
3. 依次运行 `AuthApplication`、`SystemApplication`、`OperationApplication`、`IntegrationApplication`、`GatewayApplication`。
4. 其余第一阶段服务按需运行：`TrainingApplication`、`ForecastApplication`、`AiApplication`、`FileApplication`、`MessageApplication`、`SchedulerApplication`。

启动 `IntegrationApplication` 前，在 IDEA Run Configuration 的 Environment variables 中配置 `HUALALA_APP_SECRET` 和 `HR_BUTLER_APP_SECRET`。两个第三方平台的非敏感参数均可通过 `application.yml` 中声明的环境变量覆盖，任何密钥都禁止提交到仓库。

人力管家还支持以下非敏感环境变量：`HR_BUTLER_URL`、`HR_BUTLER_CORP_NAME`、`HR_BUTLER_APP_ID`、`HR_BUTLER_POST_CONCURRENCY`、`HR_BUTLER_MAX_ATTEMPTS`。PC 商家端可分别手动触发“部门组织”“岗位职位”“员工用户”全量同步；同步用户默认不开放登录权限。

用户体系已完成端侧拆分：平台认证和 RBAC 使用 `sys_platform_user`、`sys_platform_user_role`；商家认证和 RBAC 使用 `sys_merchant_user`、`sys_merchant_user_role`、`sys_merchant_user_store`。历史统一表已归档为 `_legacy` 表，运行时代码不得访问。执行 V008 后必须重启认证、系统、运营、集成和网关服务，使旧会话后的权限检查全部切换到新表。

核心端口：网关 `8080`、认证 `9200`、系统 `9201`、运营内容 `9202`、第三方集成 `9206`。`tql-store-common` 是公共模块，无需启动。

## 构建

```powershell
mvn -DskipTests package
```

本地联调的所有前端请求均通过 `http://localhost:8080` 网关访问。
