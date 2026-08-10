CREATE TABLE IF NOT EXISTS integration_hll_kingdee_store_mapping (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    hll_shop_id BIGINT NOT NULL,
    kingdee_org_id BIGINT NOT NULL,
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_hll_kingdee_mapping_hll (tenant_id,hll_shop_id),
    UNIQUE KEY uk_hll_kingdee_mapping_kingdee (tenant_id,kingdee_org_id),
    KEY idx_hll_kingdee_mapping_time (tenant_id,update_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='哗啦啦与金蝶门店映射';

INSERT INTO sys_menu
    (id,tenant_id,parent_id,menu_name,menu_type,route_name,route_path,component_key,
     icon,permission_code,client_type,sort_order,visible,status,deleted)
VALUES
    (268,10001,206,'门店映射','MENU','MerchantStoreMapping','/system/store-mapping',
     'store-mapping','IconLink','merchant:integration:sync:view','MERCHANT',30,1,1,0)
ON DUPLICATE KEY UPDATE parent_id=206,menu_name=VALUES(menu_name),menu_type='MENU',
    route_path=VALUES(route_path),component_key=VALUES(component_key),icon=VALUES(icon),
    permission_code=VALUES(permission_code),sort_order=VALUES(sort_order),visible=1,status=1,deleted=0;

INSERT IGNORE INTO sys_role_menu (role_id,menu_id)
SELECT id,268 FROM sys_role
WHERE tenant_id=10001 AND client_type='MERCHANT' AND role_code='MERCHANT_ADMIN';
