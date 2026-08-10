ALTER TABLE kingdee_business_unit
    ADD COLUMN parent_id BIGINT NULL COMMENT '本地父业务单元ID' AFTER org_name,
    ADD COLUMN parent_source_id VARCHAR(64) NULL COMMENT '金蝶父业务单元ID' AFTER parent_id,
    ADD COLUMN parent_org_number VARCHAR(64) NULL COMMENT '父业务单元编码' AFTER parent_source_id,
    ADD COLUMN tree_level INT NOT NULL DEFAULT 0 COMMENT '组织树层级，根节点为0' AFTER parent_org_number,
    ADD COLUMN tree_path VARCHAR(2000) NULL COMMENT '组织编码层级路径' AFTER tree_level,
    ADD KEY idx_kingdee_business_unit_parent (tenant_id, parent_id),
    ADD KEY idx_kingdee_business_unit_parent_number (tenant_id, parent_org_number);

ALTER TABLE kingdee_business_unit
    MODIFY COLUMN id BIGINT NOT NULL AUTO_INCREMENT COMMENT '本地主键',
    MODIFY COLUMN tenant_id BIGINT NOT NULL COMMENT '租户ID',
    MODIFY COLUMN source_id VARCHAR(64) NULL COMMENT '金蝶业务单元ID',
    MODIFY COLUMN org_number VARCHAR(64) NOT NULL COMMENT '金蝶业务单元编码',
    MODIFY COLUMN org_name VARCHAR(200) NOT NULL COMMENT '金蝶业务单元名称',
    MODIFY COLUMN matched_store_id BIGINT NULL COMMENT '已映射的SaaS门店ID',
    MODIFY COLUMN active TINYINT NOT NULL DEFAULT 1 COMMENT '是否有效：1有效，0失效',
    MODIFY COLUMN raw_json JSON NOT NULL COMMENT '金蝶接口原始数据',
    MODIFY COLUMN sync_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最近同步时间',
    MODIFY COLUMN create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    MODIFY COLUMN update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    COMMENT = '金蝶业务单元本地镜像';

DROP TEMPORARY TABLE IF EXISTS tmp_kingdee_business_unit_tree;
CREATE TEMPORARY TABLE tmp_kingdee_business_unit_tree (
    id BIGINT NOT NULL PRIMARY KEY,
    parent_id BIGINT NULL,
    parent_source_id VARCHAR(64) NULL,
    parent_org_number VARCHAR(64) NULL,
    tree_level INT NOT NULL,
    tree_path VARCHAR(2000) NULL
);

INSERT INTO tmp_kingdee_business_unit_tree
    (id, parent_id, parent_source_id, parent_org_number, tree_level, tree_path)
SELECT c.id,
       (SELECT p.id
          FROM kingdee_business_unit p
         WHERE p.tenant_id = c.tenant_id
           AND p.active = 1
           AND CHAR_LENGTH(p.org_number) < CHAR_LENGTH(c.org_number)
           AND c.org_number LIKE CONCAT(p.org_number, '%')
         ORDER BY CHAR_LENGTH(p.org_number) DESC
         LIMIT 1),
       (SELECT p.source_id
          FROM kingdee_business_unit p
         WHERE p.tenant_id = c.tenant_id
           AND p.active = 1
           AND CHAR_LENGTH(p.org_number) < CHAR_LENGTH(c.org_number)
           AND c.org_number LIKE CONCAT(p.org_number, '%')
         ORDER BY CHAR_LENGTH(p.org_number) DESC
         LIMIT 1),
       (SELECT p.org_number
          FROM kingdee_business_unit p
         WHERE p.tenant_id = c.tenant_id
           AND p.active = 1
           AND CHAR_LENGTH(p.org_number) < CHAR_LENGTH(c.org_number)
           AND c.org_number LIKE CONCAT(p.org_number, '%')
         ORDER BY CHAR_LENGTH(p.org_number) DESC
         LIMIT 1),
       (SELECT COUNT(*) - 1
          FROM kingdee_business_unit p
         WHERE p.tenant_id = c.tenant_id
           AND p.active = 1
           AND c.org_number LIKE CONCAT(p.org_number, '%')),
       (SELECT GROUP_CONCAT(p.org_number ORDER BY CHAR_LENGTH(p.org_number), p.org_number SEPARATOR '/')
          FROM kingdee_business_unit p
         WHERE p.tenant_id = c.tenant_id
           AND p.active = 1
           AND c.org_number LIKE CONCAT(p.org_number, '%'))
  FROM kingdee_business_unit c
 WHERE c.active = 1;

UPDATE kingdee_business_unit c
JOIN tmp_kingdee_business_unit_tree t ON t.id = c.id
   SET c.parent_id = t.parent_id,
       c.parent_source_id = t.parent_source_id,
       c.parent_org_number = t.parent_org_number,
       c.tree_level = t.tree_level,
       c.tree_path = t.tree_path;

DROP TEMPORARY TABLE tmp_kingdee_business_unit_tree;
