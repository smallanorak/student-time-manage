package com.studenttimemanage.reward.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 奖励目标数据访问。family_id 为隔离边界。 */
@Repository
public class GoalRepository {

    private final JdbcTemplate jdbcTemplate;

    public GoalRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insertGoal(GoalRow row) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO reward_goal (family_id, student_id, creator_id, goal_name, goal_type, target_value, "
                            + "window_type, reward_type, reward_points, reward_goods_id, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)",
                    PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setLong(1, row.familyId());
            ps.setLong(2, row.studentId());
            ps.setLong(3, row.creatorId());
            ps.setString(4, row.goalName());
            ps.setInt(5, row.goalType());
            ps.setInt(6, row.targetValue());
            ps.setObject(7, row.windowType());
            ps.setInt(8, row.rewardType());
            ps.setObject(9, row.rewardPoints());
            ps.setObject(10, row.rewardGoodsId());
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public Optional<GoalRow> findGoal(long id, long familyId) {
        return jdbcTemplate.query(
                "SELECT * FROM reward_goal WHERE id = ? AND family_id = ? AND is_deleted = 0",
                (rs, n) -> map(rs), id, familyId).stream().findFirst();
    }

    public List<GoalRow> listGoals(long familyId, long studentId) {
        return jdbcTemplate.query(
                "SELECT * FROM reward_goal WHERE family_id = ? AND student_id = ? AND is_deleted = 0 ORDER BY id DESC",
                (rs, n) -> map(rs), familyId, studentId);
    }

    public void updateGoal(GoalRow row) {
        jdbcTemplate.update(
                "UPDATE reward_goal SET goal_name = ?, goal_type = ?, target_value = ?, window_type = ?, reward_type = ?, "
                        + "reward_points = ?, reward_goods_id = ? WHERE id = ? AND family_id = ?",
                row.goalName(), row.goalType(), row.targetValue(), row.windowType(), row.rewardType(),
                row.rewardPoints(), row.rewardGoodsId(), row.id(), row.familyId());
    }

    public void markAchieved(long id, LocalDateTime achieveTime) {
        jdbcTemplate.update("UPDATE reward_goal SET status = 1, achieve_time = ? WHERE id = ?", achieveTime, id);
    }

    public void rollbackNotAchieved(long id) {
        jdbcTemplate.update("UPDATE reward_goal SET status = 0, achieve_time = NULL WHERE id = ?", id);
    }

    public void markFulfilled(long id, LocalDateTime fulfillTime) {
        jdbcTemplate.update("UPDATE reward_goal SET status = 2, fulfill_time = ? WHERE id = ?", fulfillTime, id);
    }

    public void cancelGoal(long id) {
        jdbcTemplate.update("UPDATE reward_goal SET status = 3 WHERE id = ?", id);
    }

    private GoalRow map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new GoalRow(rs.getLong("id"), rs.getLong("family_id"), rs.getLong("student_id"), rs.getLong("creator_id"),
                rs.getString("goal_name"), rs.getInt("goal_type"), rs.getInt("target_value"),
                (Integer) rs.getObject("window_type"), rs.getInt("reward_type"),
                (Integer) rs.getObject("reward_points"), (Long) rs.getObject("reward_goods_id"), rs.getInt("status"),
                rs.getTimestamp("achieve_time") == null ? null : rs.getTimestamp("achieve_time").toLocalDateTime(),
                rs.getTimestamp("fulfill_time") == null ? null : rs.getTimestamp("fulfill_time").toLocalDateTime());
    }

    public record GoalRow(Long id, Long familyId, Long studentId, Long creatorId, String goalName, int goalType,
                          int targetValue, Integer windowType, int rewardType, Integer rewardPoints,
                          Long rewardGoodsId, int status, LocalDateTime achieveTime, LocalDateTime fulfillTime) {
    }
}
