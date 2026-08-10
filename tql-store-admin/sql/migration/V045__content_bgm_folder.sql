USE tql_store_saas;

ALTER TABLE ops_content_bgm
    ADD COLUMN folder_id BIGINT NOT NULL DEFAULT 0 COMMENT '所属文件夹ID，0表示未分类' AFTER original_file_name;

ALTER TABLE ops_content_bgm
    ADD KEY idx_content_bgm_folder (tenant_id, folder_id, deleted);
