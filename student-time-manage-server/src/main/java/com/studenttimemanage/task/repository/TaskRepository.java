package com.studenttimemanage.task.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * 任务模板与实例的数据访问。family_id 为隔离边界。
 */
@Repository
public class TaskRepository {

    private final JdbcTemplate jdbcTemplate;

    public TaskRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insertTemplate(TemplateRow t) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO task_template (family_id, student_id, creator_id, name, task_desc, cycle_type, "
                            + "cycle_value, start_time, end_time, points_rule, points_value, overtime_points, "
                            + "reminder_interval, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setLong(1, t.familyId());
            ps.setLong(2, t.studentId());
            ps.setLong(3, t.creatorId());
            ps.setString(4, t.name());
            ps.setString(5, t.taskDesc());
            ps.setInt(6, t.cycleType());
            ps.setString(7, t.cycleValue());
            ps.setTime(8, java.sql.Time.valueOf(t.startTime()));
            ps.setTime(9, java.sql.Time.valueOf(t.endTime()));
            ps.setInt(10, t.pointsRule());
            ps.setInt(11, t.pointsValue());
            if (t.overtimePoints() == null) {
                ps.setNull(12, java.sql.Types.INTEGER);
            } else {
                ps.setInt(12, t.overtimePoints());
            }
            ps.setInt(13, t.reminderInterval());
            ps.setInt(14, t.status());
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public Optional<TemplateRow> findTemplate(long id, long familyId) {
        return jdbcTemplate.query(
                "SELECT id, family_id, student_id, creator_id, name, task_desc, cycle_type, cycle_value, "
                        + "start_time, end_time, points_rule, points_value, overtime_points, reminder_interval, status "
                        + "FROM task_template WHERE id = ? AND family_id = ? AND is_deleted = 0",
                (rs, n) -> mapTemplate(rs), id, familyId).stream().findFirst();
    }

    public List<TemplateRow> listTemplates(long familyId, Long studentId) {
        if (studentId == null) {
            return jdbcTemplate.query(
                    "SELECT * FROM task_template WHERE family_id = ? AND is_deleted = 0 ORDER BY id DESC",
                    (rs, n) -> mapTemplate(rs), familyId);
        }
        return jdbcTemplate.query(
                "SELECT * FROM task_template WHERE family_id = ? AND student_id = ? AND is_deleted = 0 ORDER BY id DESC",
                (rs, n) -> mapTemplate(rs), familyId, studentId);
    }

    public List<TemplateRow> listEnabledTemplates() {
        return jdbcTemplate.query(
                "SELECT * FROM task_template WHERE status = 0 AND is_deleted = 0",
                (rs, n) -> mapTemplate(rs));
    }

    public void updateTemplate(TemplateRow t) {
        jdbcTemplate.update(
                "UPDATE task_template SET name = ?, task_desc = ?, cycle_type = ?, cycle_value = ?, start_time = ?, "
                        + "end_time = ?, points_rule = ?, points_value = ?, overtime_points = ?, reminder_interval = ? "
                        + "WHERE id = ? AND family_id = ?",
                t.name(), t.taskDesc(), t.cycleType(), t.cycleValue(), java.sql.Time.valueOf(t.startTime()),
                java.sql.Time.valueOf(t.endTime()), t.pointsRule(), t.pointsValue(), t.overtimePoints(),
                t.reminderInterval(), t.id(), t.familyId());
    }

    public void updateTemplateStatus(long id, long familyId, int status) {
        jdbcTemplate.update("UPDATE task_template SET status = ? WHERE id = ? AND family_id = ?", status, id, familyId);
    }

    public boolean existsInstance(long templateId, long studentId, LocalDate taskDate) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM task_instance WHERE template_id = ? AND student_id = ? AND task_date = ?",
                Integer.class, templateId, studentId, taskDate);
        return count != null && count > 0;
    }

    public long insertInstance(InstanceRow i) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO task_instance (family_id, template_id, student_id, task_name, task_desc, task_date, "
                            + "start_at, end_at, status, points_rule, points_value, overtime_points) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setLong(1, i.familyId());
            ps.setLong(2, i.templateId());
            ps.setLong(3, i.studentId());
            ps.setString(4, i.taskName());
            ps.setString(5, i.taskDesc());
            ps.setDate(6, java.sql.Date.valueOf(i.taskDate()));
            ps.setTimestamp(7, java.sql.Timestamp.valueOf(i.startAt()));
            ps.setTimestamp(8, java.sql.Timestamp.valueOf(i.endAt()));
            ps.setInt(9, i.status());
            ps.setInt(10, i.pointsRule());
            ps.setInt(11, i.pointsValue());
            ps.setObject(12, i.overtimePoints());
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public Optional<InstanceView> findInstance(long id, long familyId) {
        return jdbcTemplate.query(
                "SELECT * FROM task_instance WHERE id = ? AND family_id = ? AND is_deleted = 0",
                (rs, n) -> mapInstance(rs), id, familyId).stream().findFirst();
    }

    public List<InstanceView> listInstances(long familyId, long studentId, LocalDate from, LocalDate to) {
        return jdbcTemplate.query(
                "SELECT * FROM task_instance WHERE family_id = ? AND student_id = ? AND task_date BETWEEN ? AND ? "
                        + "ORDER BY start_at ASC",
                (rs, n) -> mapInstance(rs), familyId, studentId, from, to);
    }

    public List<LocalDate> listDoneDates(long familyId, long studentId) {
        return jdbcTemplate.query(
                "SELECT DISTINCT task_date FROM task_instance WHERE family_id = ? AND student_id = ? AND status = 2 "
                        + "AND is_deleted = 0 ORDER BY task_date",
                (rs, n) -> rs.getDate("task_date").toLocalDate(), familyId, studentId);
    }

    public List<InstanceView> findExpiredNotStarted(LocalDateTime now) {
        return jdbcTemplate.query(
                "SELECT * FROM task_instance WHERE status = 0 AND end_at < ? AND is_deleted = 0",
                (rs, n) -> mapInstance(rs), now);
    }

    public void updateCheckIn(long id, LocalDateTime checkInTime, String remark, String attachments) {
        jdbcTemplate.update(
                "UPDATE task_instance SET check_in_time = ?, review_note = ?, attachments = ?, status = 1 WHERE id = ?",
                checkInTime, remark, attachments, id);
    }

    public void updateReview(long id, int status, long reviewerId, LocalDateTime reviewTime,
                             String reviewNote, int actualPoints) {
        jdbcTemplate.update(
                "UPDATE task_instance SET status = ?, reviewer_id = ?, review_time = ?, review_note = ?, "
                        + "actual_points = ? WHERE id = ?",
                status, reviewerId, reviewTime, reviewNote, actualPoints, id);
    }

    public void updateStatus(long id, int status, String note) {
        jdbcTemplate.update("UPDATE task_instance SET status = ?, review_note = ? WHERE id = ?", status, note, id);
    }

    public void markOvertime(long id) {
        jdbcTemplate.update("UPDATE task_instance SET is_overtime = 1 WHERE id = ?", id);
    }

    private InstanceView mapInstance(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new InstanceView(
                rs.getLong("id"), rs.getLong("family_id"), rs.getLong("template_id"), rs.getLong("student_id"),
                rs.getString("task_name"), rs.getString("task_desc"), rs.getDate("task_date").toLocalDate(),
                rs.getTimestamp("start_at").toLocalDateTime(), rs.getTimestamp("end_at").toLocalDateTime(),
                rs.getInt("status"), rs.getInt("points_rule"), rs.getInt("points_value"),
                rs.getTimestamp("check_in_time") == null ? null : rs.getTimestamp("check_in_time").toLocalDateTime(),
                rs.getString("attachments"),
                rs.getLong("reviewer_id") == 0 ? null : rs.getLong("reviewer_id"),
                rs.getTimestamp("review_time") == null ? null : rs.getTimestamp("review_time").toLocalDateTime(),
                rs.getString("review_note"), rs.getInt("is_overtime"), rs.getInt("actual_points"),
                (Integer) rs.getObject("overtime_points"));
    }

    private TemplateRow mapTemplate(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new TemplateRow(
                rs.getLong("id"), rs.getLong("family_id"), rs.getLong("student_id"), rs.getLong("creator_id"),
                rs.getString("name"), rs.getString("task_desc"), rs.getInt("cycle_type"), rs.getString("cycle_value"),
                rs.getTime("start_time").toLocalTime(), rs.getTime("end_time").toLocalTime(),
                rs.getInt("points_rule"), rs.getInt("points_value"),
                (Integer) rs.getObject("overtime_points"), rs.getInt("reminder_interval"), rs.getInt("status"));
    }

    public record TemplateRow(Long id, Long familyId, Long studentId, Long creatorId, String name, String taskDesc,
                              Integer cycleType, String cycleValue, LocalTime startTime, LocalTime endTime,
                              Integer pointsRule, Integer pointsValue, Integer overtimePoints,
                              Integer reminderInterval, Integer status) {
    }

    public record InstanceRow(Long familyId, Long templateId, Long studentId, String taskName, String taskDesc,
                              LocalDate taskDate, LocalDateTime startAt, LocalDateTime endAt, Integer status,
                              Integer pointsRule, Integer pointsValue, Integer overtimePoints) {
    }

    public record InstanceView(Long id, Long familyId, Long templateId, Long studentId, String taskName, String taskDesc,
                                LocalDate taskDate, LocalDateTime startAt, LocalDateTime endAt, Integer status,
                                Integer pointsRule, Integer pointsValue, LocalDateTime checkInTime,
                                String attachments, Long reviewerId, LocalDateTime reviewTime, String reviewNote,
                                Integer isOvertime, Integer actualPoints, Integer overtimePoints) {
    }
}
