# TQL Store SaaS 项目总览与开发指南

> 状态：当前有效  
> 最后核对：2026-08-11  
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
└─ tql-store-app/            # 当前 uni-app x 移动端工程
```

当前 `tql-store-app` 已是 uni-app x 工程：`manifest.json` 包含 `uni-app-x` 配置，入口为 `App.uvue` 与 `main.uts`，页面使用 `.uvue`。目录名称保留为 `tql-store-app`，不能据此把它误判为普通 uni-app。`tql-store-app-x` 与 `tql-store-uniappx` 都不是当前目录，也不得另建平行移动端工程。

## 3. 应用与模块边界

### 3.1 PC 与移动端

- `tql-store-web/apps/platform`：平台运营人员使用，允许跨商户能力，但必须显式授权并审计。
- `tql-store-web/apps/merchant`：商家总部、部门和门店角色使用，所有数据限定当前租户及数据范围。
- `tql-store-web/packages/*`：共享 API、认证、配置、类型和 UI；共享包不承载某个应用专属页面编排。
- `tql-store-app`：门店和员工移动执行端，聚焦任务、采集、盘点、处理和提醒，不复制 PC 管理后台。页面和组件使用 `.uvue`，逻辑使用 `.uts`，入口使用 `App.uvue` 与 `main.uts`；开发规则见 `docs/development/uni-app-x-development.md`，移动端页面模板与体验规范见 `tql-store-app/docs/ui/README.md`。

PC Web 与 App 都按内聚业务职责拆分。页面只负责上下文、生命周期、导航和子模块编排；API、类型、状态、校验、格式化、权限、设备能力和独立业务区块进入所属模块。禁止把多个业务流程和所有技术职责堆进一个页面、组件、Store 或万能工具文件；同时不按行数机械拆分，不创建没有独立语义和复用/测试价值的空壳组件。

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

`tql-store-ai` 当前提供商家工作台“同庆楼 Agent”的第一阶段只读问答能力，使用本地 Ollama 模型。Agent 只保存自身的租户会话、消息和运行审计，不直接读取其他业务模块数据库，也不执行业务写操作。后续经营数据查询应由 system、operation、cost 和 integration 提供受权限与数据范围保护的工具 API。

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

使用 HBuilderX 打开 `tql-store-app` 并按目标平台运行。`unpackage/` 是构建输出；页面与组件位于 `pages/`、`components/`，只使用 `.uvue`；业务逻辑位于 `api/`、`stores/`、`types/` 和 `config/`，只使用 `.uts`。工程入口是 `App.uvue` 和 `main.uts`，`manifest.json` 已声明 `"uni-app-x"`。

普通 uni-app 代码不属于迁移输入：不得创建 `.vue` 页面/业务组件，不得引入 `.js`、`.ts` 业务模块，不得照搬普通 uni-app 的 `App.vue`、`main.js`/`main.ts`、Vuex/Pinia、Vite 插件或依赖 JavaScript/WebView 的插件方案。

使用 `navigationStyle: "custom"` 的 uni-app x 页面必须把状态栏和底部 Home Indicator 作为独立安全区结构处理。HBuilderX 版本未写入源码，开发和交付时必须声明实际使用版本。页面应在 `onReady` 后通过 `uni.getWindowInfo()` 读取 `statusBarHeight` 与 `safeAreaInsets.bottom`，把像素值传给独立占位层，并在深色/浅色页面切换时通过 `uni.setNavigationBarColor` 同步系统状态栏前景色。接口地址和 Web 预览代理必须在当前 uni-app x 工程中实现、验证，不得沿用旧普通 uni-app 的 Vite 方案。包含 UTS 原生插件的 iOS 真机验证需要制作匹配的自定义运行基座。

## 6. 数据库与 API 约束

- 已执行迁移不可改名、改内容或复用版本号。
- 当前未提交迁移中已经出现重复版本 `V027` 和 `V041`；合入前必须重新编号并核对实际执行历史。
- 所有表、字段必须有完整中文注释；租户业务表需要租户字段和相应索引。
- API 统一经网关，对新增接口补齐认证、权限、租户范围、参数校验和异常处理。
- 第三方字段映射和重试/幂等逻辑集中在 integration 边界，不散落到页面或控制器。
- 商家 Agent 接口统一位于 `/api/ai/merchant-agent/**`，只接受网关注入的商家身份。会话必须同时按 `tenant_id` 和 `user_id` 校验归属；模型未配置或不可用时保留失败审计，但不能伪造经营数据。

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
| `design-qa.md` 与 QA 截图 | 本地走查记录 | 需要复盘则移入外部交付目录，否则删除 |
| `docs/plans/2026-07-*` | 多数针对旧移动端或已完成设计 | 先确认是否仍需追溯，再移入 `docs/archive/plans/` |
| `docs/框架搭建开发文档.md` | 早期目标与当前事实混合 | 已由本文件承接有效内容；建议归档，不继续维护 |

### 必须保留

- `sql/init/`、`sql/migration/`、`sql/check/` 与必要的 `sql/local/`。
- `pnpm-lock.yaml`、所有 `pom.xml`、源码和测试；必须保留 `tql-store-app` 的 `.uvue`、`.uts` 与配置源码。
- 未提交的 AI 内容、金蝶、门店映射、系统门店等业务代码，除非逐项确认不再需要。

## 8. 当前需要优先处理的工程风险

1. 先解决重复数据库迁移版本 `V027`、`V041`，否则不同环境可能执行不同脚本。
2. 将 4GB 本地素材从源码目录迁到可配置的数据根目录或对象存储，仓库只保存元数据和示例。
3. 为当前 `tql-store-app` 同步 CI 和 CODEOWNERS，并增加对 `.vue`、`.js`、`.ts` 移动端业务源码的阻断检查。
4. 识别 `training`、`forecast`、`ai`、`file`、`message`、`scheduler` 的实际运行需求；没有独立部署理由的模块可以保留代码边界但暂不部署，避免“空服务微服务化”。
5. 逐步把已落地的实施计划回写到产品/架构文档，避免 `docs/plans` 成为唯一事实来源。

## 9. 文档维护规则

仓库入口、当前事实、设计规范和实施计划必须分层：`README.md` 负责导航，本文负责当前事实，专题目录负责深入规则，`plans/` 只负责阶段性交付。任何代码变更如果改变模块边界、启动方式、权限、数据模型或公开接口，都必须同步更新对应长期文档。
