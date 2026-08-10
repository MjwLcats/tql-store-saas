USE tql_store_saas;
SET NAMES utf8mb4;

ALTER TABLE integration_hll_kingdee_store_mapping
    ADD COLUMN hr_org_id BIGINT NULL COMMENT '人力管家组织ID' AFTER kingdee_org_id,
    ADD UNIQUE KEY uk_store_hr_org_mapping (tenant_id, hr_org_id);

ALTER TABLE integration_hll_kingdee_store_mapping
    COMMENT = '系统门店与金蝶业务单元、人力管家组织映射表';