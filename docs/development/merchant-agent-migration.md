# 商家 Agent 数据库迁移与回滚

## 迁移

商家工作台 Agent 使用 `sql/migration/V046__merchant_agent_conversation.sql` 创建以下租户级治理表：

- `ai_agent_conversation`：会话及用户归属。
- `ai_agent_message`：用户与智能体消息。
- `ai_agent_run`：模型调用状态、耗时及脱敏错误。

执行后必须运行 `sql/check/validate_database_comments.sql`，两个无效注释计数都应为 `0`。

## 回滚

该功能上线前可按依赖顺序备份并删除 `ai_agent_run`、`ai_agent_message`、`ai_agent_conversation`。上线并产生真实会话后不得直接删表；应先停用 `/api/ai/merchant-agent/**` 路由，导出审计数据并确认数据保留期限，再执行单独审批的回滚脚本。

回滚数据库不会影响 system、operation、cost 或 integration 的业务数据。
