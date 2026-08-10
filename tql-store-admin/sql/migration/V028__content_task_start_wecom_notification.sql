USE tql_store_saas;

ALTER TABLE sys_merchant_user
    ADD COLUMN wecom_user_id VARCHAR(128) DEFAULT NULL COMMENT '企业微信成员UserID' AFTER phone;

ALTER TABLE ops_content_employee_task
    ADD COLUMN start_notice_status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
        COMMENT '开始通知状态：PENDING、PROCESSING、SENT、FAILED' AFTER current_stage,
    ADD COLUMN start_notice_attempts INT NOT NULL DEFAULT 0 AFTER start_notice_status,
    ADD COLUMN start_notice_time DATETIME(3) DEFAULT NULL AFTER start_notice_attempts,
    ADD COLUMN start_notice_error VARCHAR(500) DEFAULT NULL AFTER start_notice_time,
    ADD KEY idx_content_task_start_notice
        (start_notice_status, start_notice_attempts, deleted);

