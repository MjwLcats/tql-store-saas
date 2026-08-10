USE tql_store_saas;

CREATE TABLE IF NOT EXISTS ops_content_material_folder (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '文件夹ID',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    material_type VARCHAR(16) NOT NULL COMMENT '素材类型：VIDEO/IMAGE',
    parent_id BIGINT NOT NULL DEFAULT 0 COMMENT '父文件夹ID，0表示根目录',
    folder_name VARCHAR(128) NOT NULL COMMENT '文件夹名称',
    sort_order INT NOT NULL DEFAULT 0 COMMENT '排序号',
    create_by BIGINT DEFAULT NULL COMMENT '创建人',
    create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    update_by BIGINT DEFAULT NULL COMMENT '更新人',
    update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (id),
    KEY idx_content_material_folder_tenant (tenant_id, material_type, parent_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI内容中心素材文件夹';

ALTER TABLE ops_content_material
    ADD COLUMN folder_id BIGINT NOT NULL DEFAULT 0 COMMENT '所属文件夹ID，0表示未分类' AFTER material_type;

ALTER TABLE ops_content_material
    DROP KEY idx_content_material_tenant_type,
    ADD KEY idx_content_material_tenant_type (tenant_id, material_type, folder_id, deleted, enabled);

ALTER TABLE ops_content_material
    ADD KEY idx_content_material_folder (tenant_id, folder_id, deleted);
