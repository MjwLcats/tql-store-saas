USE tql_store_saas;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS kingdee_outbound_sync_task (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    range_start DATE NOT NULL,
    range_end DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    total_items INT NOT NULL DEFAULT 0,
    success_items INT NOT NULL DEFAULT 0,
    failed_items INT NOT NULL DEFAULT 0,
    created_by BIGINT NOT NULL,
    started_at DATETIME NULL,
    finished_at DATETIME NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_kingdee_sync_task (tenant_id, create_time, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='金蝶领料出库同步父任务';

CREATE TABLE IF NOT EXISTS kingdee_outbound_sync_item (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    task_id BIGINT NOT NULL,
    store_id BIGINT NOT NULL,
    store_name VARCHAR(160) NOT NULL,
    org_number VARCHAR(64) NOT NULL,
    business_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    current_page INT NOT NULL DEFAULT 0,
    remote_total INT NOT NULL DEFAULT 0,
    received_count INT NOT NULL DEFAULT 0,
    saved_count INT NOT NULL DEFAULT 0,
    retry_count INT NOT NULL DEFAULT 0,
    error_message VARCHAR(1000) NULL,
    started_at DATETIME NULL,
    finished_at DATETIME NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_kingdee_sync_item (task_id, store_id, business_date),
    KEY idx_kingdee_sync_item_poll (tenant_id, task_id, status, id),
    CONSTRAINT fk_kingdee_sync_item_task FOREIGN KEY (task_id) REFERENCES kingdee_outbound_sync_task(id),
    CONSTRAINT fk_kingdee_sync_item_store FOREIGN KEY (store_id) REFERENCES sys_merchant_organization(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='金蝶领料出库门店日期子任务';

CREATE TABLE IF NOT EXISTS kingdee_outbound_staging (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    item_id BIGINT NOT NULL,
    source_bill_id BIGINT NOT NULL,
    source_entry_id BIGINT NOT NULL,
    raw_json JSON NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_kingdee_staging_entry (item_id, source_bill_id, source_entry_id),
    KEY idx_kingdee_staging_item (tenant_id, item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='金蝶领料出库同步暂存数据';

CREATE TABLE IF NOT EXISTS kingdee_outbound_bill (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    store_id BIGINT NOT NULL,
    source_bill_id BIGINT NOT NULL,
    bill_no VARCHAR(100) NOT NULL,
    bill_status VARCHAR(32) NULL,
    bill_status_name VARCHAR(100) NULL,
    org_number VARCHAR(64) NOT NULL,
    org_name VARCHAR(160) NULL,
    business_date DATE NOT NULL,
    audit_time DATETIME NULL,
    department_number VARCHAR(64) NULL,
    department_name VARCHAR(160) NULL,
    requester_number VARCHAR(64) NULL,
    requester_name VARCHAR(100) NULL,
    remark VARCHAR(500) NULL,
    raw_json JSON NOT NULL,
    sync_item_id BIGINT NOT NULL,
    sync_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_kingdee_outbound_bill (tenant_id, source_bill_id),
    KEY idx_kingdee_outbound_query (tenant_id, store_id, business_date, bill_no),
    CONSTRAINT fk_kingdee_outbound_store FOREIGN KEY (store_id) REFERENCES sys_merchant_organization(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='金蝶领料出库单';

CREATE TABLE IF NOT EXISTS kingdee_outbound_entry (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    bill_id BIGINT NOT NULL,
    source_entry_id BIGINT NOT NULL,
    sequence_no INT NULL,
    material_id BIGINT NULL,
    material_code VARCHAR(100) NULL,
    material_name VARCHAR(255) NULL,
    warehouse_code VARCHAR(100) NULL,
    warehouse_name VARCHAR(160) NULL,
    quantity DECIMAL(20,6) NOT NULL DEFAULT 0,
    base_quantity DECIMAL(20,6) NOT NULL DEFAULT 0,
    unit_price DECIMAL(20,6) NULL,
    amount DECIMAL(20,6) NULL,
    lot_number VARCHAR(100) NULL,
    raw_json JSON NOT NULL,
    UNIQUE KEY uk_kingdee_outbound_entry (tenant_id, bill_id, source_entry_id),
    KEY idx_kingdee_outbound_material (tenant_id, material_code),
    CONSTRAINT fk_kingdee_outbound_entry_bill FOREIGN KEY (bill_id) REFERENCES kingdee_outbound_bill(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='金蝶领料出库单明细';

INSERT INTO sys_menu
    (id, tenant_id, parent_id, menu_name, route_name, route_path, component_key,
     icon, permission_code, client_type, sort_order, visible, status, deleted)
VALUES
    (267, 10001, 246, '金蝶出库单', 'MerchantKingdeeOutbound', '/integration/kingdee-outbound',
     'kingdee-outbound', 'IconExport', 'merchant:integration:sync:view', 'MERCHANT', 40, 1, 1, 0)
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), route_path=VALUES(route_path),
    component_key=VALUES(component_key), icon=VALUES(icon), permission_code=VALUES(permission_code),
    parent_id=VALUES(parent_id), sort_order=VALUES(sort_order), visible=1, status=1, deleted=0;

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT id, 267 FROM sys_role
WHERE tenant_id=10001 AND client_type='MERCHANT' AND role_code='MERCHANT_ADMIN';
