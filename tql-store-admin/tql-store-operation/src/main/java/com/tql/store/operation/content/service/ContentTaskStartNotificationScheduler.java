package com.tql.store.operation.content.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(prefix = "wecom.notification", name = "enabled", havingValue = "true")
public class ContentTaskStartNotificationScheduler {

    private final JdbcTemplate jdbcTemplate;
    private final WeComNotificationService notificationService;

    public ContentTaskStartNotificationScheduler(
            JdbcTemplate jdbcTemplate,
            WeComNotificationService notificationService) {
        this.jdbcTemplate = jdbcTemplate;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelayString = "${wecom.notification.scan-delay-ms:30000}")
    public void notifyStartedTasks() {
        List<StartNoticeTask> tasks = jdbcTemplate.query("""
                SELECT task.id, task.plan_name, task.deadline,
                       COALESCE(NULLIF(user.wecom_user_id, ''), user.employee_number) AS wecom_user_id
                FROM ops_content_employee_task task
                JOIN ops_content_plan plan
                  ON plan.id = task.plan_id AND plan.tenant_id = task.tenant_id AND plan.deleted = 0
                JOIN ops_content_activity activity
                  ON activity.id = plan.activity_id AND activity.tenant_id = task.tenant_id
                 AND activity.deleted = 0 AND activity.status = 'ACTIVE'
                JOIN sys_merchant_user user
                  ON user.id = task.employee_id AND user.tenant_id = task.tenant_id AND user.deleted = 0
                WHERE task.deleted = 0
                  AND activity.start_time <= CURRENT_TIMESTAMP(3)
                  AND task.start_notice_status IN ('PENDING', 'FAILED')
                  AND task.start_notice_attempts < 5
                ORDER BY activity.start_time, task.id
                LIMIT 100
                """, (rs, rowNum) -> new StartNoticeTask(
                rs.getLong("id"), rs.getString("plan_name"),
                rs.getTimestamp("deadline").toLocalDateTime().toString(),
                rs.getString("wecom_user_id")));
        tasks.forEach(this::send);
    }

    private void send(StartNoticeTask task) {
        int claimed = jdbcTemplate.update("""
                UPDATE ops_content_employee_task
                SET start_notice_status = 'PROCESSING',
                    start_notice_attempts = start_notice_attempts + 1,
                    start_notice_error = NULL
                WHERE id = ? AND deleted = 0
                  AND start_notice_status IN ('PENDING', 'FAILED')
                  AND start_notice_attempts < 5
                """, task.id());
        if (claimed != 1) return;
        try {
            if (task.wecomUserId() == null || task.wecomUserId().isBlank()) {
                throw new IllegalStateException("员工未维护企业微信UserID或员工工号");
            }
            notificationService.sendTaskStart(
                    task.wecomUserId(), task.id(), task.planName(), task.deadline());
            jdbcTemplate.update("""
                    UPDATE ops_content_employee_task
                    SET start_notice_status = 'SENT', start_notice_time = CURRENT_TIMESTAMP(3)
                    WHERE id = ?
                    """, task.id());
        } catch (Exception error) {
            jdbcTemplate.update("""
                    UPDATE ops_content_employee_task
                    SET start_notice_status = 'FAILED', start_notice_error = ?
                    WHERE id = ?
                    """, abbreviate(error.getMessage()), task.id());
        }
    }

    private String abbreviate(String value) {
        if (value == null) return "未知错误";
        return value.length() <= 500 ? value : value.substring(0, 500);
    }

    private record StartNoticeTask(long id, String planName, String deadline, String wecomUserId) {
    }
}
