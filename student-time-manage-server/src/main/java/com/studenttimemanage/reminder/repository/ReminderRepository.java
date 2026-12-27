package com.studenttimemanage.reminder.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 提醒计划与发送记录数据访问。family_id 为隔离边界。 */
@Repository
public class ReminderRepository {

    private final JdbcTemplate jdbcTemplate;

    public ReminderRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insertPlan(long familyId, long instanceId, long studentId, LocalDateTime planTime, String channel) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO reminder_record (family_id, task_instance_id, student_id, plan_time, channel, "
                            + "send_status, send_count) VALUES (?, ?, ?, ?, ?, 0, 0)",
                    PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setLong(1, familyId);
            ps.setLong(2, instanceId);
            ps.setLong(3, studentId);
            ps.setTimestamp(4, java.sql.Timestamp.valueOf(planTime));
            ps.setString(5, channel);
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public List<ReminderRow> listPending(LocalDateTime now) {
        return jdbcTemplate.query(
                "SELECT * FROM reminder_record WHERE send_status = 0 AND plan_time <= ? AND is_deleted = 0",
                (rs, n) -> map(rs), now);
    }

    public Optional<ReminderRow> findById(long id) {
        return jdbcTemplate.query("SELECT * FROM reminder_record WHERE id = ?", (rs, n) -> map(rs), id)
                .stream().findFirst();
    }

    public void markSent(long id, LocalDateTime sentAt) {
        jdbcTemplate.update("UPDATE reminder_record SET send_status = 1, send_count = send_count + 1, sent_at = ? "
                + "WHERE id = ?", sentAt, id);
    }

    public void markFailed(long id) {
        jdbcTemplate.update("UPDATE reminder_record SET send_status = 2, send_count = send_count + 1 WHERE id = ?", id);
    }

    public void terminateByInstance(long instanceId) {
        jdbcTemplate.update("UPDATE reminder_record SET send_status = 3 WHERE task_instance_id = ? AND send_status = 0",
                instanceId);
    }

    private ReminderRow map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new ReminderRow(rs.getLong("id"), rs.getLong("family_id"), rs.getLong("task_instance_id"),
                rs.getLong("student_id"), rs.getTimestamp("plan_time").toLocalDateTime(), rs.getString("channel"),
                rs.getInt("send_status"), rs.getInt("send_count"),
                rs.getTimestamp("sent_at") == null ? null : rs.getTimestamp("sent_at").toLocalDateTime());
    }

    public record ReminderRow(Long id, Long familyId, Long instanceId, Long studentId, LocalDateTime planTime,
                              String channel, int sendStatus, int sendCount, LocalDateTime sentAt) {
    }
}
