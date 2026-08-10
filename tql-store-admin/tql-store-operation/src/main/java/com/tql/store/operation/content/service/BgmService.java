package com.tql.store.operation.content.service;

import com.tql.store.operation.content.model.BgmItemView;
import com.tql.store.operation.content.model.BgmSaveRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class BgmService {
    private final JdbcTemplate jdbcTemplate;
    public BgmService(JdbcTemplate jdbcTemplate) { this.jdbcTemplate = jdbcTemplate; }

    public List<BgmItemView> list(Long tenantId, Long folderId, String keyword, String videoType, String mood, Boolean enabled) {
        String safeKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        String safeType = videoType == null || videoType.isBlank() ? null : videoType;
        String safeMood = mood == null || mood.isBlank() ? null : mood;
        StringBuilder sql = new StringBuilder("""
                SELECT id, bgm_name, file_url, original_file_name, folder_id, video_type, mood, energy_level,
                       vocal_type, bpm, duration_seconds, copyright_status, copyright_note, enabled, update_time
                FROM ops_content_bgm WHERE tenant_id = ? AND deleted = 0
                  AND (? IS NULL OR bgm_name LIKE CONCAT('%', ?, '%'))
                  AND (? IS NULL OR video_type = ?) AND (? IS NULL OR mood = ?)
                  AND (? IS NULL OR enabled = ?)
                """);
        List<Object> params = new ArrayList<>();
        params.add(tenantId);
        params.add(safeKeyword);
        params.add(safeKeyword);
        params.add(safeType);
        params.add(safeType);
        params.add(safeMood);
        params.add(safeMood);
        params.add(enabled);
        params.add(enabled);
        if (folderId != null) {
            sql.append(" AND folder_id = ?");
            params.add(folderId);
        }
        sql.append(" ORDER BY update_time DESC, id DESC");
        return jdbcTemplate.query(sql.toString(), (rs, i) -> new BgmItemView(rs.getLong("id"), rs.getString("bgm_name"),
                rs.getString("file_url"), rs.getString("original_file_name"), rs.getLong("folder_id"),
                rs.getString("video_type"), rs.getString("mood"), rs.getString("energy_level"),
                rs.getString("vocal_type"), (Integer) rs.getObject("bpm"), (Integer) rs.getObject("duration_seconds"),
                rs.getString("copyright_status"), rs.getString("copyright_note"), rs.getBoolean("enabled"),
                rs.getTimestamp("update_time").toLocalDateTime()), params.toArray());
    }

    @Transactional public Long create(Long tenantId, Long userId, BgmSaveRequest r) {
        jdbcTemplate.update("""
                INSERT INTO ops_content_bgm (tenant_id,bgm_name,file_url,original_file_name,folder_id,video_type,mood,energy_level,
                vocal_type,bpm,duration_seconds,copyright_status,copyright_note,enabled,create_by,update_by)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, tenantId,r.bgmName().trim(),r.fileUrl(),r.originalFileName(),r.folderId(),r.videoType(),r.mood(),r.energyLevel(),
                r.vocalType(),r.bpm(),r.durationSeconds(),r.copyrightStatus(),r.copyrightNote(),r.enabled(),userId,userId);
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }
    @Transactional public void update(Long tenantId, Long userId, Long id, BgmSaveRequest r) {
        int rows=jdbcTemplate.update("""
                UPDATE ops_content_bgm SET bgm_name=?,file_url=?,original_file_name=?,folder_id=?,video_type=?,mood=?,energy_level=?,
                vocal_type=?,bpm=?,duration_seconds=?,copyright_status=?,copyright_note=?,enabled=?,update_by=?
                WHERE id=? AND tenant_id=? AND deleted=0
                """,r.bgmName().trim(),r.fileUrl(),r.originalFileName(),r.folderId(),r.videoType(),r.mood(),r.energyLevel(),
                r.vocalType(),r.bpm(),r.durationSeconds(),r.copyrightStatus(),r.copyrightNote(),r.enabled(),userId,id,tenantId);
        if(rows==0) throw new IllegalArgumentException("BGM不存在");
    }
    @Transactional public void move(Long tenantId, Long userId, Long id, Long folderId) {
        int rows = jdbcTemplate.update("""
                UPDATE ops_content_bgm SET folder_id = ?, update_by = ?
                WHERE id = ? AND tenant_id = ? AND deleted = 0
                """, folderId, userId, id, tenantId);
        if (rows == 0) throw new IllegalArgumentException("BGM不存在");
    }
    @Transactional public void delete(Long tenantId, Long userId, Long id) {
        int rows=jdbcTemplate.update("UPDATE ops_content_bgm SET deleted=1,update_by=? WHERE id=? AND tenant_id=? AND deleted=0",userId,id,tenantId);
        if(rows==0) throw new IllegalArgumentException("BGM不存在");
    }
}
