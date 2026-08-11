# 文档中心

文档只保留一个入口。本页回答“去哪找、写到哪”，`PROJECT_GUIDE.md` 回答“系统现在是什么”。

## 当前有效文档

| 文档 | 作用 | 维护时机 |
| --- | --- | --- |
| [PROJECT_GUIDE.md](PROJECT_GUIDE.md) | 项目架构、模块边界、开发方式和强制约束 | 架构、模块、启动方式或核心规则变化时 |
| [BOM与盘点迁移基线.md](BOM与盘点迁移基线.md) | BOM 与盘点兼容迁移基线 | 成本域表结构或兼容策略变化时 |
| [商家 Agent 数据库迁移与回滚](development/merchant-agent-migration.md) | Agent 会话治理表、迁移验证和回滚要求 | Agent 数据模型或保留策略变化时 |
| [uni-app x 移动端开发规范](development/uni-app-x-development.md) | App 技术、目录、编码和验证规范 | App 技术基线、HBuilderX 或目标平台变化时 |
| [plans/](plans/) | 有日期的方案与实施计划 | 方案评审和交付过程中 |
| [前端 UI 规范](../tql-store-web/docs/ui/README.md) | PC 页面模板、组件、交互与审查规范 | 设计系统变化时 |
| [App 设计体系](../tql-store-app/docs/ui/README.md) | uni-app x 页面模板、视觉、组件、交互、适配和验收规范 | App 设计系统或移动体验变化时 |

## 标准目录

```text
docs/
├─ README.md                 # 唯一索引
├─ PROJECT_GUIDE.md          # 当前事实的总文档
├─ architecture/             # 架构图、边界、ADR
├─ product/                  # 角色、业务域、流程、指标
├─ development/              # 环境、测试、数据库、研发流程
├─ operations/               # 部署、监控、备份、故障手册
├─ plans/                    # YYYY-MM-DD-topic.md，阶段性计划
└─ archive/                  # 已失效但需追溯的旧文档
```

目录按需创建，禁止先建立大量空目录。某个主题不足以独立维护时，先写入 `PROJECT_GUIDE.md`。

## 文档生命周期

- 长期有效规则写入总文档或对应专题，不写入计划。
- 计划完成后，将仍然有效的结论回写长期文档；计划本身保留为历史记录。
- 被替代的文档移动到 `archive/`，开头标注替代文档和失效日期。
- 文档必须描述已实现、已决定或明确标注为“规划”的内容，不能把目标结构写成当前结构。
- 根目录仅保留 `README.md`、`CONTRIBUTING.md`、`AGENTS.md` 等仓库入口文件。

## 现有文档处理结论

- `框架搭建开发文档.md` 是早期目标设计，部分内容已过时；其仍有效内容已整理进 `PROJECT_GUIDE.md`，后续只作为历史参考。
- `design-qa.md` 是本地页面检查记录，不属于长期项目文档，已被忽略，可在确认不再复盘后删除。
- `plans/2026-07-*` 对应已删除的普通 uni-app 移动端或已完成事项，不再作为当前实现依据；其中 `.vue`、JavaScript、Vite 和旧目录方案严禁复制到 uni-app x，可统一归档。
- `plans/2026-08-06-material-library-reference-matrix-design.md` 仍对应当前 AI 内容中心工作，应保留并在落地后回写产品/架构文档。
