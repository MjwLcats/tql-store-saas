CREATE TABLE IF NOT EXISTS kingdee_business_unit (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    source_id VARCHAR(64) NULL,
    org_number VARCHAR(64) NOT NULL,
    org_name VARCHAR(200) NOT NULL,
    matched_store_id BIGINT NULL,
    active TINYINT NOT NULL DEFAULT 1,
    raw_json JSON NOT NULL,
    sync_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_kingdee_business_unit_tenant_number (tenant_id, org_number),
    KEY idx_kingdee_business_unit_store (tenant_id, matched_store_id),
    KEY idx_kingdee_business_unit_name (tenant_id, org_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='金蝶业务单元本地镜像';
