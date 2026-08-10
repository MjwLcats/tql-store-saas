ALTER TABLE ops_content_platform_account
    ADD COLUMN platform_homepage_url VARCHAR(500) NULL COMMENT '平台账号主页地址' AFTER platform_account_id;
