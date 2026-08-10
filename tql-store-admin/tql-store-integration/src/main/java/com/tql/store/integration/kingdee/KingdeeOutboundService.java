package com.tql.store.integration.kingdee;

import com.tql.store.common.api.PageResult;
import com.tql.store.integration.kingdee.KingdeeOutboundModels.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class KingdeeOutboundService {
    private final JdbcTemplate jdbc;
    private final KingdeeOutboundClient client;
    private final KingdeeOutboundRepository repository;
    private final KingdeeOutboundProperties properties;
    private final java.util.concurrent.Executor taskExecutor;

    public KingdeeOutboundService(JdbcTemplate jdbc, KingdeeOutboundClient client,
                                  KingdeeOutboundRepository repository, KingdeeOutboundProperties properties,
                                  @Qualifier("integrationTaskExecutor") java.util.concurrent.Executor taskExecutor) {
        this.jdbc = jdbc;
        this.client = client;
        this.repository = repository;
        this.properties = properties;
        this.taskExecutor = taskExecutor;
    }

    public List<StoreOption> stores(Long tenantId) {
        return jdbc.query("""
                SELECT s.id,COALESCE(s.store_code,s.org_code) store_code,s.org_name,
                       k.org_number kingdee_org_number
                FROM sys_merchant_organization s
                LEFT JOIN kingdee_business_unit k
                  ON k.tenant_id=s.tenant_id AND k.matched_store_id=s.id AND k.active=1
                WHERE s.tenant_id=? AND s.org_type='STORE' AND s.status=1 AND s.deleted=0
                ORDER BY s.sort_order,s.id
                """, (rs,n) -> {
            String code=rs.getString("store_code");
            String mapped=rs.getString("kingdee_org_number");
            return new StoreOption(rs.getLong("id"),code,rs.getString("org_name"),
                    mapped!=null?mapped:(code.toUpperCase().startsWith("BU")?code:"BU"+code));
        }, tenantId);
    }

    @Transactional
    public int syncOrganizations(Long tenantId, Long userId) {
        List<com.fasterxml.jackson.databind.JsonNode> all = new ArrayList<>();
        for (int page = 1; ; page++) {
            KingdeeOutboundClient.Page result = client.fetchOrganizations(page);
            if (result.rows() != null && result.rows().isArray()) {
                result.rows().forEach(row -> {
                    if (row.path("number").asText("").startsWith("BU")) all.add(row);
                });
            }
            if (result.rows() == null || !result.rows().isArray() || result.rows().isEmpty()
                    || page * result.pageSize() >= result.totalCount()) break;
        }
        if (all.isEmpty()) throw new IllegalStateException("金蝶未返回 BU 业务单元，保留原本地组织数据");
        jdbc.update("UPDATE kingdee_business_unit SET active=0 WHERE tenant_id=?", tenantId);
        for (var row : all) {
            String number = row.path("number").asText();
            String name = row.path("name").asText();
            jdbc.update("""
                    INSERT INTO kingdee_business_unit
                      (tenant_id,source_id,org_number,org_name,matched_store_id,active,raw_json,sync_time)
                    VALUES (?,?,?,?,?,1,?,NOW())
                    ON DUPLICATE KEY UPDATE source_id=VALUES(source_id),org_name=VALUES(org_name),
                      matched_store_id=VALUES(matched_store_id),active=1,raw_json=VALUES(raw_json),sync_time=NOW()
                    """, tenantId, row.path("id").asText(null), number, name, null, row.toString());
        }
        rebuildOrganizationTree(tenantId);
        matchStores(tenantId);
        jdbc.update("""
                INSERT INTO integration_sync_task
                  (tenant_id,provider,data_type,sync_mode,trigger_type,status,total_count,
                   success_count,failed_count,created_by,started_at,finished_at,create_time)
                VALUES (?,'KINGDEE','ORGANIZATION','FULL','MANUAL','SUCCESS',?,?,0,?,NOW(),NOW(),NOW())
                """,tenantId,all.size(),all.size(),userId);
        Long historyId=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        jdbc.update("""
                INSERT INTO integration_sync_log
                  (tenant_id,task_id,log_level,stage,message,detail)
                VALUES (?,?,'INFO','COMPLETED','金蝶业务单元同步完成',?)
                """,tenantId,historyId,"同步 "+all.size()+" 条，匹配门店 "+
                jdbc.queryForObject("SELECT COUNT(*) FROM kingdee_business_unit WHERE tenant_id=? AND active=1 AND matched_store_id IS NOT NULL",Integer.class,tenantId)+" 家");
        return all.size();
    }

    public List<java.util.Map<String,Object>> organizations(Long tenantId) {
        return jdbc.queryForList("""
                SELECT k.id,k.source_id,k.org_number,k.org_name,
                       k.parent_id,k.parent_source_id,k.parent_org_number,k.tree_level,k.tree_path,
                       k.matched_store_id,
                       s.org_name matched_store_name,k.active,k.sync_time
                FROM kingdee_business_unit k
                LEFT JOIN sys_merchant_organization s ON s.id=k.matched_store_id
                WHERE k.tenant_id=? AND k.active=1 ORDER BY k.org_number
                """, tenantId);
    }

    private void rebuildOrganizationTree(Long tenantId) {
        jdbc.execute("DROP TEMPORARY TABLE IF EXISTS tmp_kingdee_business_unit_tree");
        jdbc.execute("""
                CREATE TEMPORARY TABLE tmp_kingdee_business_unit_tree (
                  id BIGINT NOT NULL PRIMARY KEY,
                  parent_id BIGINT NULL,
                  parent_source_id VARCHAR(64) NULL,
                  parent_org_number VARCHAR(64) NULL,
                  tree_level INT NOT NULL,
                  tree_path VARCHAR(2000) NULL
                )
                """);
        try {
            jdbc.update("""
                    INSERT INTO tmp_kingdee_business_unit_tree
                      (id,parent_id,parent_source_id,parent_org_number,tree_level,tree_path)
                    SELECT c.id,
                      (SELECT p.id FROM kingdee_business_unit p
                        WHERE p.tenant_id=c.tenant_id AND p.active=1
                          AND CHAR_LENGTH(p.org_number)<CHAR_LENGTH(c.org_number)
                          AND c.org_number LIKE CONCAT(p.org_number,'%')
                        ORDER BY CHAR_LENGTH(p.org_number) DESC LIMIT 1),
                      (SELECT p.source_id FROM kingdee_business_unit p
                        WHERE p.tenant_id=c.tenant_id AND p.active=1
                          AND CHAR_LENGTH(p.org_number)<CHAR_LENGTH(c.org_number)
                          AND c.org_number LIKE CONCAT(p.org_number,'%')
                        ORDER BY CHAR_LENGTH(p.org_number) DESC LIMIT 1),
                      (SELECT p.org_number FROM kingdee_business_unit p
                        WHERE p.tenant_id=c.tenant_id AND p.active=1
                          AND CHAR_LENGTH(p.org_number)<CHAR_LENGTH(c.org_number)
                          AND c.org_number LIKE CONCAT(p.org_number,'%')
                        ORDER BY CHAR_LENGTH(p.org_number) DESC LIMIT 1),
                      (SELECT COUNT(*)-1 FROM kingdee_business_unit p
                        WHERE p.tenant_id=c.tenant_id AND p.active=1
                          AND c.org_number LIKE CONCAT(p.org_number,'%')),
                      (SELECT GROUP_CONCAT(p.org_number
                                ORDER BY CHAR_LENGTH(p.org_number),p.org_number SEPARATOR '/')
                         FROM kingdee_business_unit p
                        WHERE p.tenant_id=c.tenant_id AND p.active=1
                          AND c.org_number LIKE CONCAT(p.org_number,'%'))
                    FROM kingdee_business_unit c
                    WHERE c.tenant_id=? AND c.active=1
                    """, tenantId);
            jdbc.update("""
                    UPDATE kingdee_business_unit c
                    JOIN tmp_kingdee_business_unit_tree t ON t.id=c.id
                    SET c.parent_id=t.parent_id,
                        c.parent_source_id=t.parent_source_id,
                        c.parent_org_number=t.parent_org_number,
                        c.tree_level=t.tree_level,
                        c.tree_path=t.tree_path
                    """);
        } finally {
            jdbc.execute("DROP TEMPORARY TABLE IF EXISTS tmp_kingdee_business_unit_tree");
        }
    }

    private void matchStores(Long tenantId) {
        jdbc.update("UPDATE kingdee_business_unit SET matched_store_id=NULL WHERE tenant_id=?",tenantId);
        List<java.util.Map<String,Object>> stores=jdbc.queryForList("""
                SELECT id,COALESCE(store_code,org_code) code,org_name
                FROM sys_merchant_organization
                WHERE tenant_id=? AND org_type='STORE' AND status=1 AND deleted=0
                """,tenantId);
        for(var store:stores){
            Long storeId=((Number)store.get("id")).longValue();
            String code=String.valueOf(store.get("code"));
            String name=String.valueOf(store.get("org_name"));
            List<Long> candidates=jdbc.query("""
                    SELECT id FROM kingdee_business_unit
                    WHERE tenant_id=? AND active=1 AND
                      (UPPER(org_number)=UPPER(?) OR UPPER(org_number)=CONCAT('BU',UPPER(?)))
                    ORDER BY CHAR_LENGTH(org_number),org_number LIMIT 1
                    """,(rs,n)->rs.getLong(1),tenantId,code,code);
            if(candidates.isEmpty()) candidates=jdbc.query("""
                    SELECT id FROM kingdee_business_unit
                    WHERE tenant_id=? AND active=1 AND
                      REPLACE(REPLACE(org_name,' ',''),'　','')=REPLACE(REPLACE(?,' ',''),'　','')
                    ORDER BY CHAR_LENGTH(org_number),org_number LIMIT 1
                    """,(rs,n)->rs.getLong(1),tenantId,name);
            if(!candidates.isEmpty())
                jdbc.update("UPDATE kingdee_business_unit SET matched_store_id=? WHERE id=?",storeId,candidates.get(0));
        }
    }

    @Transactional
    public Long create(Long tenantId, Long userId, CreateTaskRequest request) {
        if (request.endDate().isBefore(request.startDate())) throw new IllegalArgumentException("结束日期不能早于开始日期");
        if (ChronoUnit.DAYS.between(request.startDate(),request.endDate()) > 30)
            throw new IllegalArgumentException("单次同步最多支持31天");
        List<StoreOption> selected=stores(tenantId).stream().filter(s->request.storeIds().contains(s.id())).toList();
        if(selected.size()!=request.storeIds().stream().distinct().count()) throw new IllegalArgumentException("包含无效或无权访问的门店");
        int total=selected.size()*(int)(ChronoUnit.DAYS.between(request.startDate(),request.endDate())+1);
        jdbc.update("""
                INSERT INTO integration_sync_task
                  (tenant_id,provider,data_type,sync_mode,trigger_type,range_start,range_end,
                   status,total_count,created_by)
                VALUES (?,'KINGDEE','OUTBOUND','FULL','MANUAL',?,?,'PENDING',?,?)
                """,tenantId,request.startDate(),request.endDate(),total,userId);
        Long integrationTaskId=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        jdbc.update("""
                INSERT INTO integration_sync_log
                  (tenant_id,task_id,log_level,stage,message,detail)
                VALUES (?,?,'INFO','QUEUED','金蝶出库单同步任务已创建',?)
                """,tenantId,integrationTaskId,"门店日期子任务 "+total+" 个");
        jdbc.update("""
                INSERT INTO kingdee_outbound_sync_task
                  (integration_task_id,tenant_id,range_start,range_end,status,total_items,created_by)
                VALUES (?,?,?,?,'PENDING',?,?)
                """,integrationTaskId,tenantId,request.startDate(),request.endDate(),total,userId);
        Long taskId=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        for(StoreOption store:selected){
            for(LocalDate date=request.startDate();!date.isAfter(request.endDate());date=date.plusDays(1)){
                jdbc.update("""
                        INSERT INTO kingdee_outbound_sync_item
                          (tenant_id,task_id,store_id,store_name,org_number,business_date,status)
                        VALUES (?,?,?,?,?,?,'PENDING')
                        """,tenantId,taskId,store.id(),store.storeName(),store.orgNumber(),date);
            }
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { taskExecutor.execute(() -> execute(taskId,tenantId)); }
        });
        return taskId;
    }

    public void execute(Long taskId,Long tenantId){
        jdbc.update("UPDATE kingdee_outbound_sync_task SET status='RUNNING',started_at=NOW() WHERE id=? AND tenant_id=? AND status='PENDING'",taskId,tenantId);
        List<ItemSource> items=jdbc.query("""
                SELECT id,store_id,org_number,business_date FROM kingdee_outbound_sync_item
                WHERE task_id=? AND tenant_id=? AND status='PENDING' ORDER BY business_date,store_id
                """,(rs,n)->new ItemSource(rs.getLong("id"),rs.getLong("store_id"),rs.getString("org_number"),rs.getDate("business_date").toLocalDate()),taskId,tenantId);
        for(ItemSource item:items) executeItem(taskId,tenantId,item);
        refreshTask(taskId,tenantId,true);
    }

    private void executeItem(Long taskId,Long tenantId,ItemSource item){
        jdbc.update("UPDATE kingdee_outbound_sync_item SET status='RUNNING',started_at=NOW(),error_message=NULL WHERE id=?",item.id());
        repository.clearStaging(tenantId,item.id());
        try{
            int page=1,received=0,total;
            do{
                KingdeeOutboundClient.Page result=fetchWithRetry(item,page);
                int staged=repository.stage(tenantId,item.id(),result.rows());
                received+=staged; total=result.totalCount();
                jdbc.update("""
                        UPDATE kingdee_outbound_sync_item
                        SET current_page=?,remote_total=?,received_count=? WHERE id=?
                        """,page,total,received,item.id());
                if(result.rows()==null||!result.rows().isArray()||result.rows().isEmpty()||page*result.pageSize()>=total) break;
                page++;
            }while(true);
            int saved=repository.replaceFromStaging(tenantId,
                    new KingdeeOutboundRepository.ItemSource(item.id(),item.storeId(),item.orgNumber(),item.businessDate()));
            jdbc.update("""
                    UPDATE kingdee_outbound_sync_item SET status='SUCCESS',saved_count=?,
                      finished_at=NOW(),error_message=NULL WHERE id=?
                    """,saved,item.id());
            repository.clearStaging(tenantId,item.id());
        }catch(Exception ex){
            jdbc.update("""
                    UPDATE kingdee_outbound_sync_item SET status='FAILED',error_message=?,
                      finished_at=NOW() WHERE id=?
                    """,shortMessage(ex),item.id());
        }
        refreshTask(taskId,tenantId,false);
    }

    private KingdeeOutboundClient.Page fetchWithRetry(ItemSource item,int page){
        Exception last=null;
        for(int attempt=1;attempt<=Math.max(1,properties.getMaxAttempts());attempt++){
            try{return client.fetch(item.businessDate(),item.orgNumber(),page);}
            catch(Exception ex){
                last=ex;
                jdbc.update("UPDATE kingdee_outbound_sync_item SET retry_count=? WHERE id=?",attempt,item.id());
                if(attempt<properties.getMaxAttempts()) try{Thread.sleep(Math.min(5000L,500L*attempt));}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException("同步被中断");}
            }
        }
        throw new IllegalStateException(last==null?"金蝶查询失败":last.getMessage(),last);
    }

    private void refreshTask(Long taskId,Long tenantId,boolean finish){
        int[] counts=jdbc.queryForObject("""
                SELECT SUM(status='SUCCESS'),SUM(status='FAILED') FROM kingdee_outbound_sync_item
                WHERE task_id=? AND tenant_id=?
                """,(rs,n)->new int[]{rs.getInt(1),rs.getInt(2)},taskId,tenantId);
        String status=finish?(counts[1]>0?(counts[0]>0?"PARTIAL_SUCCESS":"FAILED"):"SUCCESS"):"RUNNING";
        jdbc.update("""
                UPDATE kingdee_outbound_sync_task SET success_items=?,failed_items=?,status=?,
                  finished_at=CASE WHEN ? THEN NOW() ELSE finished_at END WHERE id=? AND tenant_id=?
                """,counts[0],counts[1],status,finish,taskId,tenantId);
        jdbc.update("""
                UPDATE integration_sync_task i
                JOIN kingdee_outbound_sync_task k ON k.integration_task_id=i.id
                SET i.status=?,i.success_count=?,i.failed_count=?,
                    i.started_at=COALESCE(i.started_at,k.started_at,NOW()),
                    i.finished_at=CASE WHEN ? THEN NOW() ELSE i.finished_at END,
                    i.error_message=CASE WHEN ?>0 THEN '部分门店或日期同步失败' ELSE NULL END
                WHERE k.id=? AND k.tenant_id=?
                """,status,counts[0],counts[1],finish,counts[1],taskId,tenantId);
        if(finish){
            Long integrationTaskId=jdbc.queryForObject(
                    "SELECT integration_task_id FROM kingdee_outbound_sync_task WHERE id=? AND tenant_id=?",
                    Long.class,taskId,tenantId);
            jdbc.update("""
                    INSERT INTO integration_sync_log
                      (tenant_id,task_id,log_level,stage,message,detail)
                    VALUES (?,?,?,'COMPLETED',?,?)
                    """,tenantId,integrationTaskId,counts[1]>0?"WARN":"INFO",
                    counts[1]>0?"金蝶出库单同步部分失败":"金蝶出库单同步完成",
                    "成功 "+counts[0]+"，失败 "+counts[1]);
        }
    }

    public PageResult<TaskView> tasks(Long tenantId,int page,int pageSize){
        int p=Math.max(page,1),size=Math.min(Math.max(pageSize,1),100);
        Long total=jdbc.queryForObject("SELECT COUNT(*) FROM kingdee_outbound_sync_task WHERE tenant_id=?",Long.class,tenantId);
        List<TaskView> rows=jdbc.query("""
                SELECT t.*,COALESCE(u.display_name,u.username,'系统') creator_name
                FROM kingdee_outbound_sync_task t LEFT JOIN sys_merchant_user u ON u.id=t.created_by
                WHERE t.tenant_id=? ORDER BY t.id DESC LIMIT ?,?
                """,(rs,n)->new TaskView(rs.getLong("id"),rs.getDate("range_start").toLocalDate(),rs.getDate("range_end").toLocalDate(),
                rs.getString("status"),rs.getInt("total_items"),rs.getInt("success_items"),rs.getInt("failed_items"),
                rs.getString("creator_name"),time(rs.getTimestamp("started_at")),time(rs.getTimestamp("finished_at")),time(rs.getTimestamp("create_time"))),
                tenantId,(p-1)*size,size);
        return new PageResult<>(rows,total==null?0:total,p,size);
    }

    public List<ItemView> items(Long tenantId,Long taskId){
        return jdbc.query("""
                SELECT * FROM kingdee_outbound_sync_item WHERE tenant_id=? AND task_id=? ORDER BY business_date,store_id
                """,(rs,n)->new ItemView(rs.getLong("id"),rs.getLong("task_id"),rs.getLong("store_id"),rs.getString("store_name"),
                rs.getString("org_number"),rs.getDate("business_date").toLocalDate(),rs.getString("status"),rs.getInt("current_page"),
                rs.getInt("remote_total"),rs.getInt("received_count"),rs.getInt("saved_count"),rs.getInt("retry_count"),
                rs.getString("error_message"),time(rs.getTimestamp("finished_at"))),tenantId,taskId);
    }

    public PageResult<BillView> bills(Long tenantId,Long storeId,LocalDate start,LocalDate end,String keyword,int page,int pageSize){
        int p=Math.max(page,1),size=Math.min(Math.max(pageSize,1),100);
        StringBuilder where=new StringBuilder(" WHERE b.tenant_id=? ");
        var params=new ArrayList<Object>(); params.add(tenantId);
        if(storeId!=null){where.append(" AND b.store_id=? ");params.add(storeId);}
        if(start!=null){where.append(" AND b.business_date>=? ");params.add(start);}
        if(end!=null){where.append(" AND b.business_date<=? ");params.add(end);}
        if(keyword!=null&&!keyword.isBlank()){
            String like="%"+keyword.trim()+"%";
            where.append(" AND (b.bill_no LIKE ? OR b.department_name LIKE ?) ");
            params.add(like);params.add(like);
        }
        Long total=jdbc.queryForObject("SELECT COUNT(*) FROM kingdee_outbound_bill b"+where,Long.class,params.toArray());
        params.add((p-1)*size);params.add(size);
        List<BillView> rows=jdbc.query("""
                SELECT b.*,o.org_name store_name,COUNT(e.id) entry_count,COALESCE(SUM(e.amount),0) total_amount
                FROM kingdee_outbound_bill b JOIN sys_merchant_organization o ON o.id=b.store_id
                LEFT JOIN kingdee_outbound_entry e ON e.bill_id=b.id
                """+where+" GROUP BY b.id,o.org_name ORDER BY b.business_date DESC,b.id DESC LIMIT ?,?",
                (rs,n)->new BillView(rs.getLong("id"),rs.getLong("store_id"),rs.getString("store_name"),rs.getString("bill_no"),
                rs.getString("bill_status_name"),rs.getString("org_number"),rs.getDate("business_date").toLocalDate(),
                time(rs.getTimestamp("audit_time")),rs.getString("department_name"),rs.getString("requester_name"),
                rs.getInt("entry_count"),rs.getBigDecimal("total_amount"),time(rs.getTimestamp("sync_time"))),params.toArray());
        return new PageResult<>(rows,total==null?0:total,p,size);
    }

    private java.time.LocalDateTime time(Timestamp value){return value==null?null:value.toLocalDateTime();}
    private String shortMessage(Exception ex){String v=ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage();return v.length()>900?v.substring(0,900):v;}
    private record ItemSource(Long id,Long storeId,String orgNumber,LocalDate businessDate){}
}
