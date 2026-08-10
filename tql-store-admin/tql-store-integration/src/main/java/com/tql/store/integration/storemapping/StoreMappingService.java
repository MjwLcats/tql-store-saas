package com.tql.store.integration.storemapping;

import com.tql.store.common.api.PageResult;
import com.tql.store.integration.storemapping.StoreMappingModels.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class StoreMappingService {
    private final JdbcTemplate jdbc;

    public StoreMappingService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public PageResult<MappingView> list(Long tenantId, String keyword, Boolean bound, int page, int pageSize) {
        int currentPage = Math.max(1, page);
        int size = Math.min(100, Math.max(1, pageSize));
        StringBuilder where = new StringBuilder(" WHERE s.tenant_id=? ");
        List<Object> args = new ArrayList<>();
        args.add(tenantId);
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (s.store_name LIKE ? OR s.store_code LIKE ?")
                    .append(" OR k.org_name LIKE ? OR k.org_number LIKE ?")
                    .append(" OR h.org_name LIKE ? OR h.org_code LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            args.add(like); args.add(like); args.add(like); args.add(like); args.add(like); args.add(like);
        }
        if (bound != null) {
            where.append(bound ? " AND m.id IS NOT NULL " : " AND m.id IS NULL ");
        }
        String joins = """
                FROM sys_store s
                LEFT JOIN integration_hll_kingdee_store_mapping m
                  ON m.tenant_id=s.tenant_id AND m.system_store_id=s.id
                LEFT JOIN kingdee_business_unit k
                  ON k.tenant_id=m.tenant_id AND k.id=m.kingdee_org_id
                LEFT JOIN integration_rlgj_organization h
                  ON h.tenant_id=m.tenant_id AND h.id=m.hr_org_id
                LEFT JOIN sys_merchant_user u
                  ON u.tenant_id=m.tenant_id AND u.id=m.updated_by
                """;
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + joins + where, Long.class, args.toArray());
        args.add((currentPage - 1) * size);
        args.add(size);
        List<MappingView> rows = jdbc.query("""
                SELECT s.id system_store_id,s.store_code,s.store_name,
                       m.id mapping_id,k.id kingdee_org_id,k.org_number,k.org_name,
                       h.id hr_org_id,h.org_code hr_org_code,h.org_name hr_org_name,
                       COALESCE(u.display_name,u.username) operator_name,m.update_time
                """ + joins + where + " ORDER BY (m.id IS NULL),s.store_name LIMIT ?,?",
                (rs, rowNum) -> new MappingView(
                        rs.getLong("system_store_id"), rs.getString("store_code"), rs.getString("store_name"),
                        rs.getObject("mapping_id", Long.class),
                        rs.getObject("kingdee_org_id", Long.class), rs.getString("org_number"), rs.getString("org_name"),
                        rs.getObject("hr_org_id", Long.class), rs.getString("hr_org_code"), rs.getString("hr_org_name"),
                        rs.getString("operator_name"), time(rs.getTimestamp("update_time"))), args.toArray());
        return new PageResult<>(rows, total == null ? 0 : total, currentPage, size);
    }

    public List<KingdeeOption> kingdeeOptions(Long tenantId, String keyword) {
        String search = keyword == null ? "" : keyword.trim();
        return jdbc.query("""
                SELECT k.id,k.org_number,k.org_name,(m.id IS NOT NULL) bound
                FROM kingdee_business_unit k
                LEFT JOIN integration_hll_kingdee_store_mapping m
                  ON m.tenant_id=k.tenant_id AND m.kingdee_org_id=k.id
                WHERE k.tenant_id=? AND k.active=1
                  AND (?='' OR k.org_name LIKE CONCAT('%',?,'%') OR k.org_number LIKE CONCAT('%',?,'%'))
                ORDER BY (m.id IS NOT NULL),(k.matched_store_id IS NULL),CHAR_LENGTH(k.org_number),k.org_name
                LIMIT 100
                """, (rs, rowNum) -> new KingdeeOption(rs.getLong("id"), rs.getString("org_number"),
                rs.getString("org_name"), rs.getBoolean("bound")), tenantId, search, search, search);
    }

    public List<HrOrgOption> hrOrgOptions(Long tenantId, String keyword) {
        String search = keyword == null ? "" : keyword.trim();
        return jdbc.query("""
                SELECT h.id,h.org_code,h.org_name,(m.id IS NOT NULL) bound
                FROM integration_rlgj_organization h
                LEFT JOIN integration_hll_kingdee_store_mapping m
                  ON m.tenant_id=h.tenant_id AND m.hr_org_id=h.id
                WHERE h.tenant_id=? AND h.deleted=0 AND h.valid_status=1
                  AND (?='' OR h.org_name LIKE CONCAT('%',?,'%') OR h.org_code LIKE CONCAT('%',?,'%'))
                ORDER BY (m.id IS NOT NULL),h.org_name
                LIMIT 100
                """, (rs, rowNum) -> new HrOrgOption(rs.getLong("id"), rs.getString("org_code"),
                rs.getString("org_name"), rs.getBoolean("bound")), tenantId, search, search, search);
    }

    @Transactional
    public void bind(Long tenantId, Long userId, Long systemStoreId, Long kingdeeOrgId, Long hrOrgId) {
        if (kingdeeOrgId == null && hrOrgId == null) {
            throw new IllegalArgumentException("请至少绑定一个组织");
        }
        Long hllShopId = requireSystemStore(tenantId, systemStoreId);
        if (kingdeeOrgId != null) requireKingdee(tenantId, kingdeeOrgId);
        if (hrOrgId != null) requireHrOrg(tenantId, hrOrgId);
        try {
            jdbc.update("""
                    INSERT INTO integration_hll_kingdee_store_mapping
                      (tenant_id,system_store_id,hll_shop_id,kingdee_org_id,hr_org_id,created_by,updated_by)
                    VALUES (?,?,?,?,?,?,?)
                    ON DUPLICATE KEY UPDATE hll_shop_id=VALUES(hll_shop_id),
                      kingdee_org_id=VALUES(kingdee_org_id),hr_org_id=VALUES(hr_org_id),
                      updated_by=VALUES(updated_by),update_time=NOW()
                    """, tenantId, systemStoreId, hllShopId, kingdeeOrgId, hrOrgId, userId, userId);
        } catch (DuplicateKeyException exception) {
            throw new IllegalArgumentException("该金蝶业务单元或人力管家组织已绑定其他系统门店");
        }
    }

    @Transactional
    public void unbindKingdee(Long tenantId, Long systemStoreId) {
        int changed = jdbc.update("""
                UPDATE integration_hll_kingdee_store_mapping
                SET kingdee_org_id=NULL,updated_by=updated_by,update_time=NOW()
                WHERE tenant_id=? AND system_store_id=? AND kingdee_org_id IS NOT NULL
                """, tenantId, systemStoreId);
        deleteEmptyMapping(tenantId, systemStoreId);
        if (changed == 0) {
            throw new IllegalArgumentException("该系统门店尚未绑定金蝶业务单元");
        }
    }

    @Transactional
    public void unbindHrOrg(Long tenantId, Long systemStoreId) {
        int changed = jdbc.update("""
                UPDATE integration_hll_kingdee_store_mapping
                SET hr_org_id=NULL,updated_by=updated_by,update_time=NOW()
                WHERE tenant_id=? AND system_store_id=? AND hr_org_id IS NOT NULL
                """, tenantId, systemStoreId);
        deleteEmptyMapping(tenantId, systemStoreId);
        if (changed == 0) {
            throw new IllegalArgumentException("该系统门店尚未绑定人力管家组织");
        }
    }

    private void deleteEmptyMapping(Long tenantId, Long systemStoreId) {
        jdbc.update("""
                DELETE FROM integration_hll_kingdee_store_mapping
                WHERE tenant_id=? AND system_store_id=? AND kingdee_org_id IS NULL AND hr_org_id IS NULL
                """, tenantId, systemStoreId);
    }

    private Long requireSystemStore(Long tenantId, Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT hll_shop_id FROM sys_store WHERE tenant_id=? AND id=?", tenantId, id);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("系统门店不存在");
        }
        Object value = rows.get(0).get("hll_shop_id");
        return value == null ? null : ((Number) value).longValue();
    }

    private void requireKingdee(Long tenantId, Long id) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM kingdee_business_unit WHERE tenant_id=? AND id=? AND active=1",
                Long.class, tenantId, id);
        if (count == null || count == 0) {
            throw new IllegalArgumentException("金蝶业务单元不存在");
        }
    }

    private void requireHrOrg(Long tenantId, Long id) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM integration_rlgj_organization WHERE tenant_id=? AND id=? AND deleted=0 AND valid_status=1",
                Long.class, tenantId, id);
        if (count == null || count == 0) {
            throw new IllegalArgumentException("人力管家组织不存在");
        }
    }

    private java.time.LocalDateTime time(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }
}