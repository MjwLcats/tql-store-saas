package com.tql.store.system.service;

import com.tql.store.common.api.PageResult;
import com.tql.store.system.model.SystemStoreModels.HllShopOption;
import com.tql.store.system.model.SystemStoreModels.ManagerOption;
import com.tql.store.system.model.SystemStoreModels.StoreSaveRequest;
import com.tql.store.system.model.SystemStoreModels.StoreView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class SystemStoreService {
    private static final String SOURCE_MANUAL = "MANUAL";
    private static final String SOURCE_HUALALA = "HUALALA";

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    public SystemStoreService(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
    }

    public PageResult<StoreView> list(Long tenantId, String keyword, Integer status,
                                      String sourceType, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safePageSize = Math.min(100, Math.max(1, pageSize));
        StringBuilder where = new StringBuilder(" WHERE s.tenant_id=:tenantId ");
        MapSqlParameterSource params = new MapSqlParameterSource("tenantId", tenantId);
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (s.store_code LIKE :keyword OR s.store_name LIKE :keyword "
                    + "OR u.display_name LIKE :keyword OR h.shop_name LIKE :keyword) ");
            params.addValue("keyword", "%" + keyword.trim() + "%");
        }
        if (status != null) {
            where.append(" AND s.status=:status ");
            params.addValue("status", status);
        }
        if (sourceType != null && !sourceType.isBlank()) {
            where.append(" AND s.source_type=:sourceType ");
            params.addValue("sourceType", normalizeSource(sourceType));
        }
        String joins = """
                FROM sys_store s
                LEFT JOIN integration_hll_shop h
                  ON h.id=s.hll_shop_id AND h.tenant_id=s.tenant_id
                LEFT JOIN sys_merchant_user u
                  ON u.id=s.manager_user_id AND u.tenant_id=s.tenant_id AND u.deleted=0
                """;
        Long total = namedJdbc.queryForObject("SELECT COUNT(*) " + joins + where, params, Long.class);
        params.addValue("offset", (safePage - 1) * safePageSize);
        params.addValue("pageSize", safePageSize);
        List<StoreView> records = namedJdbc.query("""
                SELECT s.id,s.parent_id,s.store_code,s.store_name,s.source_type,s.hll_shop_id,
                       h.shop_name hll_shop_name,s.manager_user_id,u.display_name manager_name,
                       u.phone manager_phone,s.city_name,s.address,s.contact_phone,
                       s.status,s.sort_order,s.create_time,s.update_time
                """ + joins + where + """
                ORDER BY s.sort_order,s.id DESC LIMIT :offset,:pageSize
                """, params, (rs, n) -> new StoreView(
                rs.getLong("id"), rs.getLong("parent_id"), rs.getString("store_code"),
                rs.getString("store_name"), rs.getString("source_type"),
                rs.getObject("hll_shop_id", Long.class), rs.getString("hll_shop_name"),
                rs.getObject("manager_user_id", Long.class), rs.getString("manager_name"),
                rs.getString("manager_phone"), rs.getString("city_name"), rs.getString("address"),
                rs.getString("contact_phone"), rs.getInt("status"), rs.getInt("sort_order"),
                rs.getTimestamp("create_time").toLocalDateTime(),
                rs.getTimestamp("update_time").toLocalDateTime()));
        return new PageResult<>(records, total == null ? 0 : total, safePage, safePageSize);
    }

    public List<HllShopOption> hllOptions(Long tenantId, String keyword, Long currentStoreId) {
        String search = keyword == null ? "" : keyword.trim();
        return jdbc.query("""
                SELECT h.id,h.external_shop_id,h.external_shop_code,h.shop_name,h.city_name,
                       h.address,h.shop_phone,(s.id IS NOT NULL) imported
                FROM integration_hll_shop h
                LEFT JOIN sys_store s
                  ON s.tenant_id=h.tenant_id AND s.hll_shop_id=h.id
                WHERE h.tenant_id=? AND h.deleted=0
                  AND h.external_shop_id IS NOT NULL AND h.external_shop_id<>''
                  AND (?='' OR h.shop_name LIKE CONCAT('%',?,'%')
                       OR h.external_shop_code LIKE CONCAT('%',?,'%')
                       OR h.external_shop_id LIKE CONCAT('%',?,'%'))
                  AND (s.id IS NULL OR s.id=?)
                ORDER BY h.shop_name LIMIT 100
                """, (rs, n) -> new HllShopOption(
                rs.getLong("id"), rs.getString("external_shop_id"),
                rs.getString("external_shop_code"), rs.getString("shop_name"),
                rs.getString("city_name"), rs.getString("address"),
                rs.getString("shop_phone"), rs.getBoolean("imported")),
                tenantId, search, search, search, search, currentStoreId);
    }

    public List<ManagerOption> managerOptions(Long tenantId, String keyword) {
        String search = keyword == null ? "" : keyword.trim();
        return jdbc.query("""
                SELECT id,display_name,phone,employee_number
                FROM sys_merchant_user
                WHERE tenant_id=? AND status=1 AND directory_visible=1 AND deleted=0
                  AND (?='' OR display_name LIKE CONCAT('%',?,'%')
                       OR phone LIKE CONCAT('%',?,'%')
                       OR employee_number LIKE CONCAT('%',?,'%'))
                ORDER BY display_name LIMIT 100
                """, (rs, n) -> new ManagerOption(
                rs.getLong("id"), rs.getString("display_name"),
                rs.getString("phone"), rs.getString("employee_number")),
                tenantId, search, search, search, search);
    }

    @Transactional
    public Long create(Long tenantId, Long operatorId, StoreSaveRequest request) {
        ResolvedStore resolved = resolve(request, tenantId, null);
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO sys_store
                      (tenant_id,parent_id,store_code,store_name,source_type,hll_shop_id,
                       manager_user_id,city_name,address,contact_phone,status,sort_order)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                    """, Statement.RETURN_GENERATED_KEYS);
            bind(ps, tenantId, request, resolved);
            return ps;
        }, keys);
        Number key = keys.getKey();
        if (key == null) throw new IllegalStateException("创建门店失败");
        return key.longValue();
    }

    @Transactional
    public void update(Long id, Long tenantId, Long operatorId, StoreSaveRequest request) {
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_store WHERE id=? AND tenant_id=?", Integer.class, id, tenantId);
        if (exists == null || exists == 0) throw new IllegalArgumentException("系统门店不存在");
        if (request.parentId() != null && request.parentId().equals(id)) {
            throw new IllegalArgumentException("门店不能选择自身作为上级");
        }
        ResolvedStore resolved = resolve(request, tenantId, id);
        int changed = jdbc.update("""
                UPDATE sys_store
                   SET parent_id=?,store_code=?,store_name=?,source_type=?,hll_shop_id=?,
                       manager_user_id=?,city_name=?,address=?,contact_phone=?,status=?,sort_order=?
                 WHERE id=? AND tenant_id=?
                """, parentId(request), resolved.code(), resolved.name(), resolved.sourceType(),
                resolved.hllShopId(), request.managerUserId(), resolved.cityName(), resolved.address(),
                resolved.phone(), normalizeStatus(request.status()), normalizeSort(request.sortOrder()),
                id, tenantId);
        if (changed == 0) throw new IllegalArgumentException("系统门店不存在");
    }

    @Transactional
    public void delete(Long id, Long tenantId) {
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_store WHERE id=? AND tenant_id=?", Integer.class, id, tenantId);
        if (exists == null || exists == 0) throw new IllegalArgumentException("系统门店不存在");
        rejectWhenReferenced("下级门店", "sys_store", "parent_id", id, tenantId);
        rejectWhenReferenced("菜品BOM", "cost_bom", "store_id", id, tenantId);
        rejectWhenReferenced("盘点任务", "cost_inventory_task", "store_id", id, tenantId);
        rejectWhenReferenced("盘点记录", "cost_inventory_count", "store_id", id, tenantId);
        rejectWhenReferenced("盘点快照", "cost_inventory_snapshot", "store_id", id, tenantId);
        rejectWhenReferenced("物料价格", "cost_material_price", "store_id", id, tenantId);
        rejectWhenReferenced("运营内容", "ops_content", "store_id", id, tenantId);
        rejectWhenReferenced("员工内容任务", "ops_content_employee_task", "store_id", id, tenantId);
        int changed = jdbc.update("DELETE FROM sys_store WHERE id=? AND tenant_id=?", id, tenantId);
        if (changed == 0) throw new IllegalArgumentException("系统门店不存在");
    }

    private void rejectWhenReferenced(String businessName, String tableName, String columnName,
                                      Long storeId, Long tenantId) {
        String sql = "SELECT COUNT(*) FROM " + tableName + " WHERE " + columnName + "=?"
                + (tenantId == null ? "" : " AND tenant_id=?");
        Integer count = tenantId == null
                ? jdbc.queryForObject(sql, Integer.class, storeId)
                : jdbc.queryForObject(sql, Integer.class, storeId, tenantId);
        if (count != null && count > 0) {
            throw new IllegalArgumentException("该门店已被" + businessName + "引用（" + count + "条），请先解除关联后再删除");
        }
    }

    private ResolvedStore resolve(StoreSaveRequest request, Long tenantId, Long currentId) {
        if (request == null) throw new IllegalArgumentException("门店信息不能为空");
        validateParent(request.parentId(), tenantId);
        validateManager(request.managerUserId(), tenantId);
        String source = normalizeSource(request.sourceType());
        if (SOURCE_HUALALA.equals(source)) {
            if (request.hllShopId() == null) throw new IllegalArgumentException("请选择哗啦啦门店");
            List<Map<String, Object>> rows = jdbc.queryForList("""
                    SELECT id,external_shop_id,external_shop_code,shop_name,city_name,address,shop_phone
                    FROM integration_hll_shop
                    WHERE id=? AND tenant_id=? AND deleted=0
                    """, request.hllShopId(), tenantId);
            if (rows.isEmpty()) throw new IllegalArgumentException("哗啦啦门店不存在或已失效");
            Integer used = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM sys_store
                    WHERE tenant_id=? AND hll_shop_id=? AND (? IS NULL OR id<>?)
                    """, Integer.class, tenantId, request.hllShopId(), currentId, currentId);
            if (used != null && used > 0) throw new IllegalArgumentException("该哗啦啦门店已创建为系统门店");
            Map<String, Object> row = rows.get(0);
            String code = string(row.get("external_shop_id"));
            if (code == null || code.isBlank()) throw new IllegalArgumentException("该哗啦啦门店缺少门店编码，暂不能导入");
            return new ResolvedStore(source, request.hllShopId(), code,
                    string(row.get("shop_name")), string(row.get("city_name")),
                    string(row.get("address")), string(row.get("shop_phone")));
        }
        String code = request.storeCode() == null ? "" : request.storeCode().trim();
        String name = request.storeName() == null ? "" : request.storeName().trim();
        if (code.isBlank() || name.isBlank()) throw new IllegalArgumentException("请输入门店编码和门店名称");
        if (code.length() > 64 || name.length() > 120) throw new IllegalArgumentException("门店编码或名称长度超出限制");
        if (trim(request.cityName()) != null && trim(request.cityName()).length() > 64)
            throw new IllegalArgumentException("城市名称长度超出限制");
        if (trim(request.address()) != null && trim(request.address()).length() > 255)
            throw new IllegalArgumentException("门店地址长度超出限制");
        if (trim(request.contactPhone()) != null && trim(request.contactPhone()).length() > 32)
            throw new IllegalArgumentException("门店电话长度超出限制");
        return new ResolvedStore(source, null, code, name, trim(request.cityName()),
                trim(request.address()), trim(request.contactPhone()));
    }

    private void validateParent(Long parentId, Long tenantId) {
        if (parentId == null || parentId == 0) return;
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_store WHERE id=? AND tenant_id=?", Integer.class, parentId, tenantId);
        if (count == null || count == 0) throw new IllegalArgumentException("上级门店不存在");
    }

    private void validateManager(Long managerId, Long tenantId) {
        if (managerId == null) return;
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM sys_merchant_user
                WHERE id=? AND tenant_id=? AND status=1 AND directory_visible=1 AND deleted=0
                """, Integer.class, managerId, tenantId);
        if (count == null || count == 0) throw new IllegalArgumentException("门店负责人不存在或已停用");
    }

    private void bind(PreparedStatement ps, Long tenantId, StoreSaveRequest request,
                      ResolvedStore resolved) throws java.sql.SQLException {
        ps.setLong(1, tenantId);
        ps.setLong(2, parentId(request));
        ps.setString(3, resolved.code());
        ps.setString(4, resolved.name());
        ps.setString(5, resolved.sourceType());
        if (resolved.hllShopId() == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, resolved.hllShopId());
        if (request.managerUserId() == null) ps.setNull(7, java.sql.Types.BIGINT); else ps.setLong(7, request.managerUserId());
        ps.setString(8, resolved.cityName());
        ps.setString(9, resolved.address());
        ps.setString(10, resolved.phone());
        ps.setInt(11, normalizeStatus(request.status()));
        ps.setInt(12, normalizeSort(request.sortOrder()));
    }

    private long parentId(StoreSaveRequest request) { return request.parentId() == null ? 0 : request.parentId(); }
    private int normalizeStatus(Integer status) { return status != null && status == 0 ? 0 : 1; }
    private int normalizeSort(Integer sort) { return sort == null ? 0 : Math.max(0, sort); }
    private String normalizeSource(String source) {
        String normalized = source == null ? SOURCE_MANUAL : source.trim().toUpperCase(Locale.ROOT);
        if (!SOURCE_MANUAL.equals(normalized) && !SOURCE_HUALALA.equals(normalized)) {
            throw new IllegalArgumentException("不支持的门店来源");
        }
        return normalized;
    }
    private String string(Object value) { return value == null ? null : String.valueOf(value); }
    private String trim(String value) { return value == null ? null : value.trim(); }

    private record ResolvedStore(
            String sourceType, Long hllShopId, String code, String name,
            String cityName, String address, String phone) {}
}
