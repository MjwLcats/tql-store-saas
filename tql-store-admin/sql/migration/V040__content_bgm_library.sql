USE tql_store_saas;

CREATE TABLE IF NOT EXISTS ops_content_bgm (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BGM ID',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    bgm_name VARCHAR(128) NOT NULL COMMENT 'BGM名称',
    file_url VARCHAR(500) NOT NULL COMMENT '音频地址',
    original_file_name VARCHAR(255) NOT NULL COMMENT '原始文件名',
    video_type VARCHAR(64) NOT NULL COMMENT '适用视频类型',
    mood VARCHAR(64) NOT NULL COMMENT '情绪氛围',
    energy_level VARCHAR(32) NOT NULL COMMENT '节奏强度',
    vocal_type VARCHAR(32) NOT NULL COMMENT '人声类型',
    bpm INT DEFAULT NULL COMMENT '每分钟节拍数',
    duration_seconds INT DEFAULT NULL COMMENT '时长（秒）',
    copyright_status VARCHAR(32) NOT NULL COMMENT '版权状态',
    copyright_note VARCHAR(255) DEFAULT NULL COMMENT '版权与商用范围说明',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用',
    create_by BIGINT DEFAULT NULL COMMENT '创建人',
    create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    update_by BIGINT DEFAULT NULL COMMENT '更新人',
    update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (id),
    KEY idx_content_bgm_tenant (tenant_id, deleted, enabled),
    KEY idx_content_bgm_classification (tenant_id, video_type, mood, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI内容中心BGM素材库';

INSERT INTO sys_menu
    (tenant_id, parent_id, menu_name, menu_type, route_name, route_path, component_key,
     icon, permission_code, client_type, sort_order, visible, status, system_builtin, deleted)
SELECT parent.tenant_id, parent.id, '基础资料', 'MENU', 'MerchantContentBaseData',
       '/content/base-data', 'ai-content', 'IconStorage', 'merchant:content:bgm:view',
       'MERCHANT', 50, 1, 1, 0, 0
FROM sys_menu parent
WHERE parent.client_type = 'MERCHANT'
  AND parent.menu_type = 'DIRECTORY'
  AND parent.parent_id = 0
  AND parent.permission_code = 'merchant:content:view'
  AND parent.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM sys_menu existing
      WHERE existing.tenant_id = parent.tenant_id
        AND existing.route_name = 'MerchantContentBaseData'
        AND existing.deleted = 0
  );

INSERT INTO sys_menu
    (tenant_id, parent_id, menu_name, menu_type, permission_code, client_type,
     sort_order, visible, status, system_builtin, deleted)
SELECT parent.tenant_id, parent.id, item.menu_name, 'BUTTON', item.permission_code,
       'MERCHANT', item.sort_order, 0, 1, 0, 0
FROM sys_menu parent
JOIN (
    SELECT '上传BGM' menu_name, 'merchant:content:bgm:create' permission_code, 10 sort_order
    UNION ALL SELECT '编辑BGM', 'merchant:content:bgm:update', 20
    UNION ALL SELECT '删除BGM', 'merchant:content:bgm:delete', 30
) item
WHERE parent.route_name = 'MerchantContentBaseData'
  AND parent.client_type = 'MERCHANT'
  AND parent.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM sys_menu existing
      WHERE existing.tenant_id = parent.tenant_id
        AND existing.permission_code = item.permission_code
        AND existing.deleted = 0
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT role.id, menu.id
FROM sys_role role
JOIN sys_menu menu ON menu.tenant_id = role.tenant_id
  AND menu.client_type = 'MERCHANT'
  AND menu.deleted = 0
  AND (menu.route_name = 'MerchantContentBaseData'
       OR menu.permission_code IN ('merchant:content:bgm:create', 'merchant:content:bgm:update', 'merchant:content:bgm:delete'))
WHERE role.client_type = 'MERCHANT'
  AND role.role_code = 'MERCHANT_ADMIN'
  AND role.status = 1;
