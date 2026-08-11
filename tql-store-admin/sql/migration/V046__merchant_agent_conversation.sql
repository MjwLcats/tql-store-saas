USE tql_store_saas;

CREATE TABLE IF NOT EXISTS ai_agent_conversation (
    id VARCHAR(36) NOT NULL COMMENT '会话ID',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    user_id BIGINT NOT NULL COMMENT '发起用户ID',
    agent_code VARCHAR(64) NOT NULL COMMENT '智能体编码',
    title VARCHAR(128) NOT NULL COMMENT '会话标题',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '会话状态：ACTIVE/CLOSED',
    create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_ai_conversation_tenant_user (tenant_id, user_id, status, update_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家智能体会话';

CREATE TABLE IF NOT EXISTS ai_agent_message (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '消息ID',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    conversation_id VARCHAR(36) NOT NULL COMMENT '会话ID',
    user_id BIGINT DEFAULT NULL COMMENT '用户ID，智能体消息为空',
    role VARCHAR(16) NOT NULL COMMENT '消息角色：USER/ASSISTANT',
    content TEXT NOT NULL COMMENT '消息内容',
    model_name VARCHAR(64) DEFAULT NULL COMMENT '生成消息使用的模型名称',
    create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_ai_message_tenant_conversation (tenant_id, conversation_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家智能体会话消息';

CREATE TABLE IF NOT EXISTS ai_agent_run (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '运行记录ID',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    conversation_id VARCHAR(36) NOT NULL COMMENT '会话ID',
    user_id BIGINT NOT NULL COMMENT '发起用户ID',
    model_name VARCHAR(64) NOT NULL COMMENT '模型名称',
    status VARCHAR(16) NOT NULL COMMENT '运行状态：RUNNING/SUCCESS/FAILED',
    duration_ms BIGINT DEFAULT NULL COMMENT '运行耗时毫秒数',
    error_message VARCHAR(500) DEFAULT NULL COMMENT '脱敏后的错误信息',
    create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_ai_run_tenant_conversation (tenant_id, conversation_id, create_time),
    KEY idx_ai_run_tenant_status (tenant_id, status, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家智能体运行审计记录';
