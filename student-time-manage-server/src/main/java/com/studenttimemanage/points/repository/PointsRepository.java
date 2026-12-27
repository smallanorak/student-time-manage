package com.studenttimemanage.points.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 积分账户与不可变流水的数据访问。family_id 为隔离边界，查询/写入由调用方带齐。
 */
@Repository
public class PointsRepository {

    private final JdbcTemplate jdbcTemplate;

    public PointsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<AccountRow> findAccount(long familyId, long studentId) {
        return jdbcTemplate.query(
                "SELECT id, cached_total FROM points_account WHERE family_id = ? AND student_id = ? AND is_deleted = 0",
                (rs, n) -> new AccountRow(rs.getLong("id"), rs.getInt("cached_total")),
                familyId, studentId).stream().findFirst();
    }

    public long createAccount(long familyId, long studentId) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO points_account (family_id, student_id, cached_total) VALUES (?, ?, 0)",
                    PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setLong(1, familyId);
            ps.setLong(2, studentId);
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public void updateAccountTotal(long accountId, int total) {
        jdbcTemplate.update("UPDATE points_account SET cached_total = ? WHERE id = ?", total, accountId);
    }

    /** 余额以流水求和为唯一依据，账户缓存可由此重建。 */
    public int sumBalance(long familyId, long studentId) {
        Integer sum = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(change_points), 0) FROM points_detail WHERE family_id = ? AND student_id = ?",
                Integer.class, familyId, studentId);
        return sum == null ? 0 : sum;
    }

    public void insertDetail(long familyId, long studentId, int changeType, int changePoints,
                             int afterPoints, String refType, Long refId, String remark, Long operatorId) {
        jdbcTemplate.update(
                "INSERT INTO points_detail (family_id, student_id, change_type, change_points, after_points, "
                        + "ref_type, ref_id, remark, operator_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                familyId, studentId, changeType, changePoints, afterPoints, refType, refId, remark, operatorId);
    }

    public int sumSince(long familyId, long studentId, LocalDateTime since) {
        Integer sum = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(change_points), 0) FROM points_detail "
                        + "WHERE family_id = ? AND student_id = ? AND created_at >= ?",
                Integer.class, familyId, studentId, since);
        return sum == null ? 0 : sum;
    }

    public long countDetails(long familyId, long studentId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM points_detail WHERE family_id = ? AND student_id = ?",
                Long.class, familyId, studentId);
        return count == null ? 0 : count;
    }

    public List<DetailRow> listDetails(long familyId, long studentId, int offset, int size) {
        return jdbcTemplate.query(
                "SELECT id, change_type, change_points, after_points, ref_type, ref_id, remark, operator_id, created_at "
                        + "FROM points_detail WHERE family_id = ? AND student_id = ? "
                        + "ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?",
                (rs, n) -> new DetailRow(
                        rs.getLong("id"), rs.getInt("change_type"), rs.getInt("change_points"),
                        rs.getInt("after_points"), rs.getString("ref_type"),
                        rs.getLong("ref_id") == 0 ? null : rs.getLong("ref_id"),
                        rs.getString("remark"),
                        rs.getLong("operator_id") == 0 ? null : rs.getLong("operator_id"),
                        rs.getTimestamp("created_at").toLocalDateTime()),
                familyId, studentId, size, offset);
    }

    public record AccountRow(Long id, Integer cachedTotal) {
    }

    public record DetailRow(Long id, Integer changeType, Integer changePoints, Integer afterPoints,
                            String refType, Long refId, String remark, Long operatorId, LocalDateTime createdAt) {
    }
}
