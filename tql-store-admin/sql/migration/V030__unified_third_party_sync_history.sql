SET @add_integration_task_id = (
    SELECT IF(COUNT(*)=0,
      'ALTER TABLE kingdee_outbound_sync_task ADD COLUMN integration_task_id BIGINT NULL AFTER id',
      'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='kingdee_outbound_sync_task'
      AND column_name='integration_task_id'
);
PREPARE add_integration_task_id_stmt FROM @add_integration_task_id;
EXECUTE add_integration_task_id_stmt;
DEALLOCATE PREPARE add_integration_task_id_stmt;

INSERT INTO integration_sync_task
    (tenant_id,provider,data_type,sync_mode,trigger_type,range_start,range_end,status,
     total_count,success_count,failed_count,error_message,created_by,started_at,finished_at,create_time)
SELECT k.tenant_id,'KINGDEE','OUTBOUND','FULL','MANUAL',k.range_start,k.range_end,k.status,
       k.total_items,k.success_items,k.failed_items,
       CASE WHEN k.failed_items>0 THEN '部分门店或日期同步失败' ELSE NULL END,
       k.created_by,k.started_at,k.finished_at,k.create_time
FROM kingdee_outbound_sync_task k
WHERE k.integration_task_id IS NULL;

UPDATE kingdee_outbound_sync_task k
JOIN integration_sync_task i
  ON i.tenant_id=k.tenant_id AND i.provider='KINGDEE' AND i.data_type='OUTBOUND'
 AND i.create_time=k.create_time AND i.created_by=k.created_by
SET k.integration_task_id=i.id
WHERE k.integration_task_id IS NULL;

INSERT INTO integration_sync_log
    (tenant_id,task_id,log_level,stage,message,detail)
SELECT i.tenant_id,i.id,
       CASE WHEN i.status IN ('FAILED','PARTIAL_SUCCESS') THEN 'WARN' ELSE 'INFO' END,
       'HISTORY_IMPORTED','金蝶历史同步记录已纳入统一记录中心',
       CONCAT('成功 ',i.success_count,'，失败 ',i.failed_count)
FROM integration_sync_task i
WHERE i.provider='KINGDEE' AND i.data_type='OUTBOUND'
  AND NOT EXISTS (
      SELECT 1 FROM integration_sync_log l
      WHERE l.tenant_id=i.tenant_id AND l.task_id=i.id
  );

INSERT INTO integration_sync_task
    (tenant_id,provider,data_type,sync_mode,trigger_type,status,total_count,success_count,
     failed_count,created_by,started_at,finished_at,create_time)
SELECT tenant_id,'KINGDEE','ORGANIZATION','FULL','MANUAL','SUCCESS',
       COUNT(*),COUNT(*),0,2991,MAX(sync_time),MAX(sync_time),MAX(sync_time)
FROM kingdee_business_unit
WHERE active=1
GROUP BY tenant_id
HAVING COUNT(*)>0
   AND NOT EXISTS (
       SELECT 1 FROM integration_sync_task i
       WHERE i.tenant_id=kingdee_business_unit.tenant_id
         AND i.provider='KINGDEE' AND i.data_type='ORGANIZATION'
   );

INSERT INTO integration_sync_log
    (tenant_id,task_id,log_level,stage,message,detail)
SELECT i.tenant_id,i.id,'INFO','HISTORY_IMPORTED','金蝶组织历史同步记录已纳入统一记录中心',
       CONCAT('同步 ',i.success_count,' 条')
FROM integration_sync_task i
WHERE i.provider='KINGDEE' AND i.data_type='ORGANIZATION'
  AND NOT EXISTS (
      SELECT 1 FROM integration_sync_log l
      WHERE l.tenant_id=i.tenant_id AND l.task_id=i.id
  );
