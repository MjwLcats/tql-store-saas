INSERT INTO sys_menu
    (id,tenant_id,parent_id,menu_name,menu_type,route_name,route_path,component_key,
     icon,permission_code,client_type,sort_order,visible,status,system_builtin,deleted)
VALUES
    (273,10001,269,'删除系统门店','BUTTON',NULL,NULL,NULL,NULL,
     'merchant:system:store:delete','MERCHANT',40,0,1,1,0)
ON DUPLICATE KEY UPDATE
    parent_id=VALUES(parent_id),menu_name=VALUES(menu_name),
    permission_code=VALUES(permission_code),sort_order=VALUES(sort_order),
    status=VALUES(status),deleted=0;

INSERT IGNORE INTO sys_role_menu(role_id,menu_id)
SELECT r.id,273
  FROM sys_role r
 WHERE r.tenant_id=10001
   AND r.client_type='MERCHANT'
   AND r.role_code='MERCHANT_ADMIN';
