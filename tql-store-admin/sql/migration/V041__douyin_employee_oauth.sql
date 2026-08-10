USE tql_store_saas;

CREATE TABLE IF NOT EXISTS ops_content_oauth_state (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '三方平台OAuth状态ID',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    employee_id BIGINT NOT NULL COMMENT '发起授权的员工ID',
    platform VARCHAR(32) NOT NULL COMMENT '授权平台：DOUYIN抖音',
    state_hash VARCHAR(64) NOT NULL COMMENT '一次性state的SHA-256摘要',
    expires_at DATETIME(3) NOT NULL COMMENT 'state过期时间',
    consumed_time DATETIME(3) DEFAULT NULL COMMENT 'state消费时间',
    create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_content_oauth_state_hash (state_hash),
    KEY idx_content_oauth_state_expiry (platform, expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='员工三方平台OAuth一次性状态表';
