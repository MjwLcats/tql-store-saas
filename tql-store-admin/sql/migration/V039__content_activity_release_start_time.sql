USE tql_store_saas;

ALTER TABLE ops_content_activity
    ADD COLUMN release_start_time DATETIME(3) DEFAULT NULL
        COMMENT '内容发布日期起始时间' AFTER start_time;

UPDATE ops_content_activity
SET release_start_time = start_time
WHERE release_start_time IS NULL;

ALTER TABLE ops_content_activity
    MODIFY COLUMN release_start_time DATETIME(3) NOT NULL COMMENT '内容发布日期起始时间',
    ADD KEY idx_content_activity_release (tenant_id, release_start_time, deleted);
