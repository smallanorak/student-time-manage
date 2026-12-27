package com.studenttimemanage.reward.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 兑换记录数据访问。family_id 为隔离边界。 */
@Repository
public class ExchangeRepository {

    private final JdbcTemplate jdbcTemplate;

    public ExchangeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insertRecord(long familyId, long studentId, long goodsId, int costPoints, long operatorId) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO exchange_record (family_id, student_id, goods_id, cost_points, status, operator_id) "
                            + "VALUES (?, ?, ?, ?, 0, ?)", PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setLong(1, familyId);
            ps.setLong(2, studentId);
            ps.setLong(3, goodsId);
            ps.setInt(4, costPoints);
            ps.setLong(5, operatorId);
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public Optional<ExchangeRow> findRecord(long id, long familyId) {
        return jdbcTemplate.query(
                "SELECT * FROM exchange_record WHERE id = ? AND family_id = ?",
                (rs, n) -> map(rs), id, familyId).stream().findFirst();
    }

    public List<ExchangeRow> listRecords(long familyId, long studentId) {
        return jdbcTemplate.query(
                "SELECT * FROM exchange_record WHERE family_id = ? AND student_id = ? ORDER BY id DESC",
                (rs, n) -> map(rs), familyId, studentId);
    }

    public void markDelivered(long id, long operatorId, String note, LocalDateTime deliverTime) {
        jdbcTemplate.update(
                "UPDATE exchange_record SET status = 1, operator_id = ?, deliver_note = ?, deliver_time = ? WHERE id = ?",
                operatorId, note, deliverTime, id);
    }

    public void markCancelled(long id, String reason) {
        jdbcTemplate.update("UPDATE exchange_record SET status = 2, deliver_note = ? WHERE id = ?", reason, id);
    }

    private ExchangeRow map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new ExchangeRow(rs.getLong("id"), rs.getLong("family_id"), rs.getLong("student_id"),
                rs.getLong("goods_id"), rs.getInt("cost_points"), rs.getInt("status"), rs.getString("deliver_note"),
                rs.getTimestamp("deliver_time") == null ? null : rs.getTimestamp("deliver_time").toLocalDateTime(),
                rs.getLong("operator_id") == 0 ? null : rs.getLong("operator_id"),
                rs.getTimestamp("created_at").toLocalDateTime());
    }

    public record ExchangeRow(Long id, Long familyId, Long studentId, Long goodsId, int costPoints, int status,
                              String deliverNote, LocalDateTime deliverTime, Long operatorId, LocalDateTime createdAt) {
    }
}
