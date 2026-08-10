USE tql_store_saas;

CREATE TABLE IF NOT EXISTS ops_content_material (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '素材ID',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    material_name VARCHAR(128) NOT NULL COMMENT '素材名称',
    material_type VARCHAR(16) NOT NULL COMMENT '素材类型：VIDEO/IMAGE',
    file_url VARCHAR(500) NOT NULL COMMENT '文件地址',
    original_file_name VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_size BIGINT NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
    category VARCHAR(64) NOT NULL COMMENT '素材分类',
    tags VARCHAR(500) DEFAULT NULL COMMENT '标签，多个标签用逗号分隔',
    description VARCHAR(1000) DEFAULT NULL COMMENT '素材说明',
    copyright_status VARCHAR(32) NOT NULL COMMENT '版权状态',
    copyright_note VARCHAR(255) DEFAULT NULL COMMENT '版权与商用范围说明',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用',
    create_by BIGINT DEFAULT NULL COMMENT '创建人',
    create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    update_by BIGINT DEFAULT NULL COMMENT '更新人',
    update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (id),
    KEY idx_content_material_tenant_type (tenant_id, material_type, deleted, enabled),
    KEY idx_content_material_category (tenant_id, material_type, category, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI内容中心素材库';

UPDATE sys_menu
SET menu_name = '素材库', icon = 'IconStorage'
WHERE client_type = 'MERCHANT'
  AND route_name = 'MerchantContentBaseData'
  AND deleted = 0;

UPDATE sys_menu
SET menu_name = CASE permission_code
    WHEN 'merchant:content:bgm:create' THEN '上传素材'
    WHEN 'merchant:content:bgm:update' THEN '编辑素材'
    WHEN 'merchant:content:bgm:delete' THEN '删除素材'
    ELSE menu_name END
WHERE client_type = 'MERCHANT'
  AND permission_code IN (
      'merchant:content:bgm:create',
      'merchant:content:bgm:update',
      'merchant:content:bgm:delete')
  AND deleted = 0;
