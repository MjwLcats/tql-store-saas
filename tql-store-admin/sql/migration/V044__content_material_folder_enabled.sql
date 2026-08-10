USE tql_store_saas;

ALTER TABLE ops_content_material_folder
    ADD COLUMN enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：1启用/0停用' AFTER folder_name;
