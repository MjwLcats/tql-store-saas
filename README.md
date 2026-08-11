# TQL Store SaaS

面向连锁餐饮企业的多租户 SaaS 平台，覆盖平台治理、商家运营、门店执行、AI 内容、成本与盘点、第三方集成等业务。仓库采用多应用、多模块结构；业务功能是否拆为独立服务，以发布、扩缩容、可用性、安全和团队边界为依据，而不是按菜单数量拆分。

## 仓库入口

| 目录 | 说明 |
| --- | --- |
| `tql-store-admin/` | Java 17 / Spring Boot / Spring Cloud 多模块后端 |
| `tql-store-web/` | Vue 3 + TypeScript + pnpm workspace，包含平台端和商家端 |
| `tql-store-app/` | 当前 uni-app x 移动端工程，使用 `.uvue` 与 `.uts` |
| `docs/` | 项目、架构、产品、研发与运维文档 |

先阅读：

1. [项目总览与开发指南](docs/PROJECT_GUIDE.md)
2. [文档索引与存放规范](docs/README.md)
3. [Codex 与工程约束](AGENTS.md)
4. [贡献流程](CONTRIBUTING.md)
5. [App 设计体系](tql-store-app/docs/ui/README.md)

## 最小启动路径

1. 准备 JDK 17、MySQL 8、Redis、Node.js 24、pnpm 11.13.1 和 HBuilderX。
2. 按 `tql-store-admin/sql/init/tql_store_saas.sql` 初始化本地数据库。
3. 启动认证、系统、运营、集成和网关服务。
4. 在 `tql-store-web` 执行 `pnpm install`，再运行 `pnpm dev:merchant` 或 `pnpm dev:platform`。
5. 移动端使用 HBuilderX 打开 `tql-store-app`；只允许 `.uvue` 页面/组件和 `.uts` 业务逻辑，禁止普通 uni-app 代码。

任何密码、Token、真实客户数据、上传素材、日志、依赖缓存和构建产物都不得提交到仓库。
