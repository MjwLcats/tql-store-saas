ALTER TABLE integration_hll_kingdee_store_mapping
    ADD COLUMN system_store_id BIGINT NULL COMMENT '系统门店ID' AFTER tenant_id,
    MODIFY COLUMN hll_shop_id BIGINT NULL COMMENT '哗啦啦门店镜像ID，仅用于来源追溯',
    ADD UNIQUE KEY uk_store_kingdee_mapping_store (tenant_id, system_store_id);

UPDATE integration_hll_kingdee_store_mapping m
JOIN sys_store s
  ON s.tenant_id = m.tenant_id
 AND s.hll_shop_id = m.hll_shop_id
SET m.system_store_id = s.id
WHERE m.system_store_id IS NULL;

ALTER TABLE integration_hll_kingdee_store_mapping
    COMMENT = '系统门店与金蝶业务单元映射表';
