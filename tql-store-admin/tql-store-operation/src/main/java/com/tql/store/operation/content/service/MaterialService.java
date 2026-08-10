package com.tql.store.operation.content.service;

import com.tql.store.operation.content.model.MaterialItemView;
import com.tql.store.operation.content.model.MaterialSaveRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class MaterialService {
    private final JdbcTemplate jdbcTemplate;

    public MaterialService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<MaterialItemView> list(Long tenantId, String materialType, Long folderId,
            String keyword, String category, Boolean enabled) {
        String safeKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        String safeCategory = category == null || category.isBlank() ? null : category.trim();
        StringBuilder sql = new StringBuilder("""
                SELECT id, material_name, material_type, folder_id, file_url, original_file_name, file_size,
                       category, tags, description, copyright_status, copyright_note, enabled, update_time
                FROM ops_content_material
                WHERE tenant_id = ? AND deleted = 0 AND material_type = ?
                """);
        List<Object> params = new ArrayList<>();
        params.add(tenantId);
        params.add(materialType);
        if (folderId != null) {
            sql.append(" AND folder_id = ?");
            params.add(folderId);
        }
        sql.append("""
                  AND (? IS NULL OR material_name LIKE CONCAT('%', ?, '%')
                       OR original_file_name LIKE CONCAT('%', ?, '%')
                       OR tags LIKE CONCAT('%', ?, '%'))
                  AND (? IS NULL OR category = ?)
                  AND (? IS NULL OR enabled = ?)
                ORDER BY update_time DESC, id DESC
                """);
        params.add(safeKeyword);
        params.add(safeKeyword);
        params.add(safeKeyword);
        params.add(safeKeyword);
        params.add(safeCategory);
        params.add(safeCategory);
        params.add(enabled);
        params.add(enabled);
        return jdbcTemplate.query(sql.toString(), (rs, i) -> new MaterialItemView(
                rs.getLong("id"), rs.getString("material_name"), rs.getString("material_type"),
                rs.getLong("folder_id"),
                rs.getString("file_url"), rs.getString("original_file_name"), rs.getLong("file_size"),
                rs.getString("category"), rs.getString("tags"), rs.getString("description"),
                rs.getString("copyright_status"), rs.getString("copyright_note"), rs.getBoolean("enabled"),
                rs.getTimestamp("update_time").toLocalDateTime()), params.toArray());
    }

    @Transactional
    public Long create(Long tenantId, Long userId, MaterialSaveRequest request) {
        jdbcTemplate.update("""
                INSERT INTO ops_content_material
                    (tenant_id, material_name, material_type, folder_id, file_url, original_file_name, file_size,
                     category, tags, description, copyright_status, copyright_note, enabled, create_by, update_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, tenantId, request.materialName().trim(), request.materialType(), request.folderId(),
                request.fileUrl(), request.originalFileName(), request.fileSize(), request.category(),
                request.tags(), request.description(), request.copyrightStatus(), request.copyrightNote(),
                request.enabled(), userId, userId);
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    @Transactional
    public void update(Long tenantId, Long userId, Long id, MaterialSaveRequest request) {
        int rows = jdbcTemplate.update("""
                UPDATE ops_content_material
                SET material_name = ?, material_type = ?, folder_id = ?, file_url = ?, original_file_name = ?,
                    file_size = ?, category = ?, tags = ?, description = ?, copyright_status = ?, copyright_note = ?,
                    enabled = ?, update_by = ?
                WHERE id = ? AND tenant_id = ? AND deleted = 0
                """, request.materialName().trim(), request.materialType(), request.folderId(), request.fileUrl(),
                request.originalFileName(), request.fileSize(), request.category(), request.tags(),
                request.description(), request.copyrightStatus(), request.copyrightNote(),
                request.enabled(), userId, id, tenantId);
        if (rows == 0) throw new IllegalArgumentException("素材不存在");
    }

    @Transactional
    public void move(Long tenantId, Long userId, Long id, Long folderId) {
        int rows = jdbcTemplate.update("""
                UPDATE ops_content_material SET folder_id = ?, update_by = ?
                WHERE id = ? AND tenant_id = ? AND deleted = 0
                """, folderId, userId, id, tenantId);
        if (rows == 0) throw new IllegalArgumentException("素材不存在");
    }

    @Transactional
    public void delete(Long tenantId, Long userId, Long id) {
        int rows = jdbcTemplate.update("""
                UPDATE ops_content_material SET deleted = 1, update_by = ?
                WHERE id = ? AND tenant_id = ? AND deleted = 0
                """, userId, id, tenantId);
        if (rows == 0) throw new IllegalArgumentException("素材不存在");
    }
}
