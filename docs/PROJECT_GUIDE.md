# TQL Store SaaS 项目总览与开发指南

> 状态：当前有效  
> 最后核对：2026-08-13  
> 事实来源：当前仓库结构、Maven/PNPM 配置、服务配置和已有设计文档。

## 1. 产品定位

TQL Store SaaS 是面向连锁餐饮企业的多租户业务平台。平台不是“把所有功能放进一个应用”的单体，也不按每个菜单机械拆服务，而是由多个端、多个业务域服务和共享基础能力组成。

主要业务范围包括：

- 平台侧：商户、套餐、权限、系统配置和跨租户治理。
- 商家与门店侧：组织、门店、员工、营业、菜品、厨房盘点、采购和经营决策。
- AI 内容中心：活动策划、短视频任务、素材/BGM、员工授权、回传、内容表现与 AI 辅助创作。
- 成本域：物料、菜品、BOM、盘点和成本核算。
- 训练、预测、消息、调度、文件与第三方系统集成。

“培训、运营、成本、预测”首先是业务能力；只有出现独立发布、扩缩容、稳定性、安全或团队边界时，才需要独立部署服务。当前 Maven 工程已经为这些边界预留模块，但空壳或轻量模块不代表必须立即微服务化。

## 2. 当前仓库结构

```text
tql-store-saas/
├─ AGENTS.md                 # 全仓 Codex/工程约束
├─ README.md                 # 人类入口
├─ CONTRIBUTING.md           # 提交和评审流程
├─ docs/                     # 长期文档与实施计划
├─ tql-store-admin/          # Java 多模块后端
├─ tql-store-web/            # PC 双应用 pnpm workspace
└─ tql-store-app/            # 当前移动端工程（uni-app x）
```

移动端固定使用 `tql-store-app`（uni-app x，uvue/uts）。该目录是当前唯一移动端工程，目录名保持稳定，不应改名或与历史目录 `tql-store-uniappx`、`tql-store-app-x` 混用；`unpackage/` 是构建产物，不得编辑或提交。

## 3. 应用与模块边界

### 3.1 PC 与移动端

- `tql-store-web/apps/platform`：平台运营人员使用，允许跨商户能力，但必须显式授权并审计。
- `tql-store-web/apps/merchant`：商家总部、部门和门店角色使用，所有数据限定当前租户及数据范围。
- `tql-store-web/packages/*`：共享 API、认证、配置、类型和 UI；共享包不承载某个应用专属页面编排。
- `tql-store-app`：门店和员工移动执行端，聚焦任务、采集、盘点、处理和提醒，不复制 PC 管理后台。

### 3.2 后端模块

| 模块 | 当前职责 | 是否应独立运行 |
| --- | --- | --- |
| `tql-store-common` | 稳定的公共响应、安全和 Web 基础类 | 否，公共依赖 |
| `tql-store-gateway` | 统一入口、路由、会话校验 | 是 |
| `tql-store-auth` | 平台/商家认证与会话 | 是 |
| `tql-store-system` | 商户、用户、角色、菜单、组织、门店等系统域 | 是 |
| `tql-store-operation` | 运营域；AI 内容中心与短视频业务当前在此 | 是 |
| `tql-store-cost` | 主数据、BOM、盘点与成本 | 按需启动 |
| `tql-store-integration` | 人力管家、哗啦啦、金蝶等外部系统适配和同步 | 是，联调时启动 |
| `tql-store-training` | 训练业务边界 | 当前按需演进 |
| `tql-store-forecast` | 预测领域入口 | 当前按需演进 |
| `tql-store-ai` | 通用 AI 模型/provider 编排边界 | 当前按需演进 |
| `tql-store-file` | 文件与对象存储边界 | 当前按需演进 |
| `tql-store-message` | 消息能力边界 | 当前按需演进 |
| `tql-store-scheduler` | 调度能力边界 | 当前按需演进 |

AI 短视频不是放在 `training`。业务流程、计划、任务、素材和表现数据属于 `tql-store-operation` 的内容域；通用 AI 生成能力可以由 `tql-store-ai` 提供；抖音/企微等外部连接按性质放在 operation 或 integration，但必须保持接口边界。

`tql-store-ai` 当前提供商家工作台“同庆楼 Agent”的第一阶段只读问答能力，使用本地 Ollama 模型。Agent 只保存自身的租户会话、消息和运行审计，不直接读取其他业务模块数据库，也不执行业务写操作。数据型问题先通过 `tql-store-system` 的受控上下文接口解析当前用户可访问门店；多门店且范围不明确时必须追问“全部门店或具体门店”，范围确认后才允许调用相应业务工具。operation、cost 和 integration 应分别提供受权限与数据范围保护的事实查询 API；没有事实结果时不得让模型推测经营数字。

## 4. SaaS 强制模型

### 4.1 租户与数据权限

- 商家业务数据必须带租户上下文；门店、组织、部门和员工数据还要叠加数据范围。
- 平台用户与商家用户的认证、RBAC 和会话保持分离。
- 前端只负责交互提示，最终权限与数据隔离必须由后端执行。
- 定时任务、异步任务、缓存、消息、上传路径和导出文件同样需要租户隔离。
- 跨租户查询必须是平台能力，显式授权并可审计，不能通过缺省 tenant 条件实现。

### 4.2 首页个性化原则

首页应由“角色 + 职责 + 数据权限 + 可用模块 + 近期行为”共同决定，而不是为每个部门复制一套首页。统一工作台由以下槽位组成：AI 发现、核心指标、异常预警、待决策/待办、趋势洞察和快捷入口。培训负责人偏重训战，市场负责人偏重内容，店长偏重营业与菜品，厨房偏重盘点，采购偏重采购与供应；相同组件按权限和优先级编排。

## 5. 本地开发

三端长期规范入口：后端遵循 `docs/development/backend-development-standard.md`；电脑端后管遵循 `tql-store-web/docs/ui/`；移动工程遵循 `tql-store-app/docs/development-standard.md` 与 `tql-store-app/docs/ui/`。界面与用户体验专业审查工具作为电脑端与移动端的合理性、交互、响应式和可访问性验收门禁，不替代字节系组件或移动端项目设计令牌。

### 5.1 依赖

- JDK 17、Maven
- MySQL 8、Redis
- Node.js 24、pnpm 11.13.1
- HBuilderX（uni-app x）
- Nacos 可选；本地默认可关闭服务发现

### 5.2 后端

数据库首次初始化使用 `tql-store-admin/sql/init/tql_store_saas.sql`。增量迁移位于 `sql/migration/`，必须按唯一、递增版本执行；本地演示数据位于 `sql/local/`，不得混入正式迁移。

基础联调建议启动：`AuthApplication`、`SystemApplication`、`OperationApplication`、`AiApplication`、`IntegrationApplication`、`GatewayApplication`。核心端口沿用当前配置：网关 8080、认证 9200、系统 9201、运营 9202、AI 9205、集成 9206。

```powershell
cd tql-store-admin
mvn test
mvn -DskipTests package
```

第三方密钥仅通过环境变量配置。执行中文 SQL 时使用 MySQL `source` 并指定 `--default-character-set=utf8mb4`；迁移后执行 `sql/check/validate_database_comments.sql`。

### 5.3 PC 前端

```powershell
cd tql-store-web
pnpm install
pnpm dev:merchant
pnpm dev:platform
pnpm verify
```

商家端默认 3101，平台端默认 3100，接口统一经 `http://localhost:8080` 网关。包管理器只使用 pnpm。

### 5.4 移动端

使用 HBuilderX 打开 `tql-store-app`，按目标平台运行。`unpackage/` 是构建输出；业务源码位于 `pages/`、`components/`、`services/`、`repositories/`、`models/`、`utils/`、`config/` 和 `platform/`。

使用 `navigationStyle: "custom"` 的 uni-app x 页面必须把状态栏和底部 Home Indicator 作为独立安全区结构处理。当前项目使用 HBuilderX 5.15；该版本原生端的安全区 CSS 变量存在失效风险，因此页面应在 `onReady` 后通过 `uni.getWindowInfo()` 读取 `statusBarHeight` 与 `safeAreaInsets.bottom`，把像素值传给独立占位层，并在深色/浅色页面切换时通过 `uni.setNavigationBarColor` 同步系统状态栏前景色。Web 本地联调使用 Vite `/api` 同源代理，App 仍直连当前局域网网关。包含 UTS 原生插件的 iOS 真机验证需要制作对应的云端自定义运行基座。

App 端解析接口数组时，不要把响应中的动态 `data` 直接强转为业务类型数组；先按 `UTSJSONObject[]` 接收，再逐项转换为业务 type。iOS 的 `Info.plist`、原生权限和 UTS 插件发生变化后，热更新业务代码不能替代基座更新，必须重新制作并安装自定义运行基座后再验收。

移动端离线任务通知由 `tql-store-message` 统一负责，App 只登记当前用户的 uni-push CID 并处理白名单深链。DCloud/个推、APNs、Harmony 和安卓厂商通道的配置、数据库迁移及验收步骤见 `docs/operations/mobile-push.md`；不得用本地通知或 App 存活时的在线透传代替进程死亡场景验收。

原生端的长详情页不要依赖页面根节点自动滚动。应使用占满可视区的纵向 `scroll-view` 承载正文，把固定操作栏和 `app-tab-bar` 放在滚动容器外，并给正文预留与“操作栏 + TabBar + Home Indicator”一致的底部空间。横向步骤条等嵌套 `scroll-view` 不得通过位移侵入下方卡片；改动后至少验证首屏、滚动到底和固定按钮上沿三处边界。

## 6. 数据库与 API 约束

- 已执行迁移不可改名、改内容或复用版本号。
- 重复版本迁移已在 2026-08-13 重编号：`V027__kingdee_outbound_sync`、`V041__content_account_platform_homepage`、`V046__merchant_agent_conversation` 保留原号；`V027__content_employee_task_creation_mode` → `V048`，`V041__douyin_employee_oauth` → `V049`，`V046__mobile_push_notification` → `V050`。后续新增迁移必须使用未占用且递增的 `V###`。
- 所有表、字段必须有完整中文注释；租户业务表需要租户字段和相应索引。
- API 统一经网关，对新增接口补齐认证、权限、租户范围、参数校验和异常处理。
- 第三方字段映射和重试/幂等逻辑集中在 integration 边界，不散落到页面或控制器。
- 商家 Agent 接口统一位于 `/api/ai/merchant-agent/**`，只接受网关注入的商家身份。会话必须同时按 `tenant_id` 和 `user_id` 校验归属；模型未配置或不可用时保留失败审计，但不能伪造经营数据。
- Agent 门店上下文由 `/api/system/agent-context/stores` 提供，按用户数据范围返回最小化的门店 ID/名称列表。AI 服务不得跨模块直查用户、组织或业务事实表。

## 7. 项目清理清单

### 可直接重建，停止服务后可删除

| 路径/文件 | 依据 | 影响 |
| --- | --- | --- |
| `tql-store-admin/**/target/` | Maven 构建产物 | 下次构建重新生成，约数百 MB |
| `tql-store-web/node_modules/` | pnpm 依赖缓存 | 需重新 `pnpm install`，约 140 MB 的主要部分 |
| `tql-store-app/unpackage/` | HBuilderX 构建产物 | 下次运行重新生成 |
| 根目录及各模块 `logs/`、`*.log` | 本地运行日志 | 删除后无法再查旧日志 |
| `.idea/`、`*.iml`、本地 `.codex-work/`、`outputs/` | IDE/工具本地状态 | 不影响源码，可按是否需要复盘决定 |
| 根目录空文件 `git` | 0 字节误建文件且已被 Git 跟踪 | 无运行影响，建议在独立提交中删除 |
| `tql-store-web/package-lock.json` | 项目声明使用 pnpm，已有 `pnpm-lock.yaml` | 删除后统一 pnpm，建议团队确认后提交 |

### 先确认数据价值，再删除或迁出源码树

| 路径 | 当前情况 | 建议 |
| --- | --- | --- |
| `tql-store-admin/data/content-assets/` | 约 4.0GB，本地上传视频/素材 | 已加入忽略；先确认是否唯一原件，迁到对象存储或仓库外数据目录后再删 |
| 移动端 `design-qa.md` | 本地走查记录 | 已于 2026-08-13 移入 `docs/archive/` |
| `docs/plans/2026-07-*` | 多数针对旧移动端或已完成设计 | 已于 2026-08-13 归档至 `docs/archive/plans/` |
| `docs/框架搭建开发文档.md` | 早期目标与当前事实混合 | 已于 2026-08-13 归档至 `docs/archive/`，有效内容由本文件承接 |

### 必须保留

- `sql/init/`、`sql/migration/`、`sql/check/` 与必要的 `sql/local/`。
- `pnpm-lock.yaml`、所有 `pom.xml`、源码、测试、当前移动端工程。
- 未提交的 AI 内容、金蝶、门店映射、系统门店等业务代码，除非逐项确认不再需要。

## 8. 当前需要优先处理的工程风险

1. ~~重复数据库迁移版本 `V027`、`V041`、`V046`~~：已于 2026-08-13 重编号为 `V048`/`V049`/`V050` 并核对依赖顺序，后续按唯一版本号执行。
2. 将 4GB 本地素材从源码目录迁到可配置的数据根目录或对象存储，仓库只保存元数据和示例。
3. ~~移动端目录名统一~~：移动端固定为 `tql-store-app`，CI、CODEOWNERS、README、AGENTS、CONTRIBUTING 已同步（2026-08-13）。
4. 识别 `training`、`forecast`、`ai`、`file`、`message`、`scheduler` 的实际运行需求；没有独立部署理由的模块可以保留代码边界但暂不部署，避免“空服务微服务化”。
5. 逐步把已落地的实施计划回写到产品/架构文档，避免 `docs/plans` 成为唯一事实来源。
6. 各服务 `application.yml` 的 MySQL/Redis 默认值指向共享开发库 `117.72.61.52` 且含默认密码；本地开发应通过 `MYSQL_*`/`REDIS_PASSWORD` 环境变量覆盖，不建议把共享库默认值提交为最终配置。

## 9. 文档维护规则

仓库入口、当前事实、设计规范和实施计划必须分层：`README.md` 负责导航，本文负责当前事实，专题目录负责深入规则，`plans/` 只负责阶段性交付。任何代码变更如果改变模块边界、启动方式、权限、数据模型或公开接口，都必须同步更新对应长期文档。
