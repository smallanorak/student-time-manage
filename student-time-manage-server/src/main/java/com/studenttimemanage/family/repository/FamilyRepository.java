package com.studenttimemanage.family.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;

/**
 * 家庭、家庭成员、操作审计的数据访问。family_id 为隔离边界，查询由调用方带齐。
 */
@Repository
public class FamilyRepository {

    private final JdbcTemplate jdbcTemplate;

    public FamilyRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insertFamily(String name, long ownerId) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO family (name, owner_id) VALUES (?, ?)", PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setString(1, name);
            ps.setLong(2, ownerId);
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public Optional<FamilyRow> findFamily(long familyId) {
        return jdbcTemplate.query(
                "SELECT id, name, owner_id, status FROM family WHERE id = ? AND is_deleted = 0",
                (rs, n) -> new FamilyRow(rs.getLong("id"), rs.getString("name"),
                        rs.getLong("owner_id"), rs.getInt("status")),
                familyId).stream().findFirst();
    }

    public long insertMember(long familyId, long userId, int role, String alias, int status) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO family_member (family_id, user_id, role, alias, status) VALUES (?, ?, ?, ?, ?)",
                    PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setLong(1, familyId);
            ps.setLong(2, userId);
            ps.setInt(3, role);
            ps.setString(4, alias);
            ps.setInt(5, status);
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public Optional<MemberRow> findMember(long familyId, long userId) {
        return jdbcTemplate.query(
                "SELECT id, family_id, user_id, role, alias, status FROM family_member WHERE family_id = ? AND user_id = ?",
                (rs, n) -> new MemberRow(rs.getLong("id"), rs.getLong("family_id"), rs.getLong("user_id"),
                        rs.getInt("role"), rs.getString("alias"), rs.getInt("status")),
                familyId, userId).stream().findFirst();
    }

    public List<MemberRow> listMembers(long familyId) {
        return jdbcTemplate.query(
                "SELECT id, family_id, user_id, role, alias, status FROM family_member WHERE family_id = ? AND is_deleted = 0",
                (rs, n) -> new MemberRow(rs.getLong("id"), rs.getLong("family_id"), rs.getLong("user_id"),
                        rs.getInt("role"), rs.getString("alias"), rs.getInt("status")),
                familyId);
    }

    /** 用户当前生效的家庭关系（status=1），用于一孩一家庭校验。 */
    public List<MemberRow> findActiveMemberships(long userId) {
        return jdbcTemplate.query(
                "SELECT id, family_id, user_id, role, alias, status FROM family_member WHERE user_id = ? AND status = 1 AND is_deleted = 0",
                (rs, n) -> new MemberRow(rs.getLong("id"), rs.getLong("family_id"), rs.getLong("user_id"),
                        rs.getInt("role"), rs.getString("alias"), rs.getInt("status")),
                userId);
    }

    public void updateMemberStatus(long memberId, int status) {
        jdbcTemplate.update("UPDATE family_member SET status = ? WHERE id = ?", status, memberId);
    }

    public int countActivePrimary(long familyId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM family_member WHERE family_id = ? AND role = 0 AND status = 1 AND is_deleted = 0",
                Integer.class, familyId);
        return count == null ? 0 : count;
    }

    public void insertAudit(long familyId, Long operatorId, String action, String targetType,
                            Long targetId, String detail) {
        jdbcTemplate.update(
                "INSERT INTO audit_log (family_id, operator_id, action, target_type, target_id, detail) VALUES (?, ?, ?, ?, ?, ?)",
                familyId, operatorId, action, targetType, targetId, detail);
    }

    public record FamilyRow(Long id, String name, Long ownerId, Integer status) {
    }

    public record MemberRow(Long id, Long familyId, Long userId, Integer role, String alias, Integer status) {
    }
}
