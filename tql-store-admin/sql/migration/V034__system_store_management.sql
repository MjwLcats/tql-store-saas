ALTER TABLE sys_store
    ADD COLUMN source_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL' COMMENT '门店来源：MANUAL手工、HUALALA哗啦啦' AFTER store_name,
    ADD COLUMN hll_shop_id BIGINT NULL COMMENT '哗啦啦门店镜像ID' AFTER source_type,
    ADD COLUMN manager_user_id BIGINT NULL COMMENT '门店负责人商家用户ID' AFTER hll_shop_id,
    ADD COLUMN city_name VARCHAR(64) NULL COMMENT '所在城市' AFTER manager_user_id,
    ADD COLUMN address VARCHAR(255) NULL COMMENT '门店地址' AFTER city_name,
    ADD COLUMN contact_phone VARCHAR(32) NULL COMMENT '门店联系电话' AFTER address,
    ADD KEY idx_store_manager (tenant_id, manager_user_id),
    ADD UNIQUE KEY uk_store_tenant_hll_shop (tenant_id, hll_shop_id);

INSERT INTO sys_menu
    (id,tenant_id,parent_id,menu_name,menu_type,route_name,route_path,component_key,
     icon,permission_code,client_type,sort_order,visible,status,system_builtin,deleted)
VALUES
    (269,10001,206,'系统门店','MENU','MerchantSystemStores','/system/stores','system-stores',
     'IconStorage','merchant:system:store:view','MERCHANT',30,1,1,1,0),
    (270,10001,269,'查询系统门店','BUTTON',NULL,NULL,NULL,NULL,
     'merchant:system:store:view','MERCHANT',10,0,1,1,0),
    (271,10001,269,'新增系统门店','BUTTON',NULL,NULL,NULL,NULL,
     'merchant:system:store:create','MERCHANT',20,0,1,1,0),
    (272,10001,269,'编辑系统门店','BUTTON',NULL,NULL,NULL,NULL,
     'merchant:system:store:update','MERCHANT',30,0,1,1,0)
ON DUPLICATE KEY UPDATE
    parent_id=VALUES(parent_id),menu_name=VALUES(menu_name),route_name=VALUES(route_name),
    route_path=VALUES(route_path),component_key=VALUES(component_key),icon=VALUES(icon),
    permission_code=VALUES(permission_code),sort_order=VALUES(sort_order),
    visible=VALUES(visible),status=VALUES(status),deleted=0;

UPDATE sys_menu
   SET sort_order=40
 WHERE id=268 AND tenant_id=10001;

INSERT IGNORE INTO sys_role_menu(role_id,menu_id)
SELECT r.id,m.id
  FROM sys_role r
  JOIN sys_menu m ON m.id IN (269,270,271,272)
 WHERE r.tenant_id=10001
   AND r.client_type='MERCHANT'
   AND r.role_code='MERCHANT_ADMIN';
