package com.tql.store.operation.content.service;

import com.tql.store.operation.content.model.MaterialFolderItemView;
import com.tql.store.operation.content.model.MaterialFolderSaveRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class MaterialFolderService {
    private final JdbcTemplate jdbcTemplate;

    public MaterialFolderService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<MaterialFolderItemView> list(Long tenantId, String materialType, String keyword, Boolean enabled, Long parentId) {
        String safeKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        StringBuilder sql = new StringBuilder("""
                SELECT f.id, f.folder_name, f.material_type, f.parent_id, f.enabled, f.sort_order, f.update_time,
                       CASE WHEN f.material_type = 'AUDIO' THEN
                         (SELECT COUNT(*) FROM ops_content_bgm b
                          WHERE b.tenant_id = f.tenant_id AND b.folder_id = f.id AND b.deleted = 0)
                       ELSE
                         (SELECT COUNT(*) FROM ops_content_material m
                          WHERE m.tenant_id = f.tenant_id AND m.folder_id = f.id AND m.deleted = 0)
                       END AS item_count
                FROM ops_content_material_folder f
                WHERE f.tenant_id = ? AND f.material_type = ? AND f.deleted = 0
                """);
        List<Object> params = new ArrayList<>();
        params.add(tenantId);
        params.add(materialType);
        if (parentId != null) {
            sql.append(" AND f.parent_id = ?");
            params.add(parentId);
        }
        if (safeKeyword != null) {
            sql.append(" AND f.folder_name LIKE CONCAT('%', ?, '%')");
            params.add(safeKeyword);
        }
        if (enabled != null) {
            sql.append(" AND f.enabled = ?");
            params.add(enabled);
        }
        sql.append(" ORDER BY f.sort_order ASC, f.update_time DESC, f.id DESC");
        return jdbcTemplate.query(sql.toString(), (rs, i) -> new MaterialFolderItemView(
                rs.getLong("id"),
                rs.getString("folder_name"),
                rs.getString("material_type"),
                rs.getLong("parent_id"),
                rs.getBoolean("enabled"),
                rs.getInt("sort_order"),
                rs.getLong("item_count"),
                rs.getTimestamp("update_time").toLocalDateTime()), params.toArray());
    }

    @Transactional
    public Long create(Long tenantId, Long userId, MaterialFolderSaveRequest request) {
        jdbcTemplate.update("""
                INSERT INTO ops_content_material_folder
                    (tenant_id, material_type, parent_id, folder_name, enabled, sort_order, create_by, update_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, tenantId, request.materialType(), request.parentId(), request.folderName().trim(),
                request.enabled(), request.sortOrder(), userId, userId);
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    @Transactional
    public void update(Long tenantId, Long userId, Long id, MaterialFolderSaveRequest request) {
        int rows = jdbcTemplate.update("""
                UPDATE ops_content_material_folder
                SET folder_name = ?, material_type = ?, parent_id = ?, enabled = ?, sort_order = ?, update_by = ?
                WHERE id = ? AND tenant_id = ? AND deleted = 0
                """, request.folderName().trim(), request.materialType(), request.parentId(),
                request.enabled(), request.sortOrder(), userId, id, tenantId);
        if (rows == 0) throw new IllegalArgumentException("文件夹不存在");
    }

    @Transactional
    public void delete(Long tenantId, Long userId, Long id) {
        String materialType = jdbcTemplate.queryForObject("""
                SELECT material_type FROM ops_content_material_folder
                WHERE id = ? AND tenant_id = ? AND deleted = 0
                """, String.class, id, tenantId);
        int rows = jdbcTemplate.update("""
                UPDATE ops_content_material_folder SET deleted = 1, update_by = ?
                WHERE id = ? AND tenant_id = ? AND deleted = 0
                """, userId, id, tenantId);
        if (rows == 0) throw new IllegalArgumentException("文件夹不存在");
        if ("AUDIO".equals(materialType)) {
            jdbcTemplate.update("""
                    UPDATE ops_content_bgm SET folder_id = 0, update_by = ?
                    WHERE tenant_id = ? AND folder_id = ? AND deleted = 0
                    """, userId, tenantId, id);
        } else {
            jdbcTemplate.update("""
                    UPDATE ops_content_material SET folder_id = 0, update_by = ?
                    WHERE tenant_id = ? AND folder_id = ? AND deleted = 0
                    """, userId, tenantId, id);
        }
    }

    public boolean exists(Long tenantId, Long id) {
        if (id == null || id == 0) return true;
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM ops_content_material_folder
                WHERE id = ? AND tenant_id = ? AND deleted = 0
                """, Integer.class, id, tenantId);
        return count != null && count > 0;
    }
}
