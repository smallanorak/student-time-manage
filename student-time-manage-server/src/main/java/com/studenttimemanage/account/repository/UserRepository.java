package com.studenttimemanage.account.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.Optional;

/**
 * 用户主表、身份绑定、登录凭证的数据访问。
 */
@Repository
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insertUser(String nickname, String avatarUrl) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO `user` (nickname, avatar_url) VALUES (?, ?)", PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setString(1, nickname);
            ps.setString(2, avatarUrl);
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public Optional<UserRow> findUserById(long userId) {
        return jdbcTemplate.query(
                "SELECT id, nickname, avatar_url FROM `user` WHERE id = ? AND is_deleted = 0",
                (rs, n) -> new UserRow(rs.getLong("id"), rs.getString("nickname"), rs.getString("avatar_url")),
                userId).stream().findFirst();
    }

    public Optional<Long> findIdentity(String identityType, String identifier) {
        return jdbcTemplate.query(
                "SELECT user_id FROM user_identity WHERE identity_type = ? AND identifier = ?",
                (rs, n) -> rs.getLong("user_id"), identityType, identifier).stream().findFirst();
    }

    public void bindIdentity(long userId, String identityType, String identifier) {
        jdbcTemplate.update(
                "INSERT INTO user_identity (user_id, identity_type, identifier) VALUES (?, ?, ?)",
                userId, identityType, identifier);
    }

    public Optional<CredentialRow> findCredentialByPhone(String phone) {
        return jdbcTemplate.query(
                "SELECT user_id, phone, password_hash FROM user_credential WHERE phone = ?",
                (rs, n) -> new CredentialRow(rs.getLong("user_id"), rs.getString("phone"), rs.getString("password_hash")),
                phone).stream().findFirst();
    }

    public void upsertCredential(long userId, String identityType, String phone, String passwordHash) {
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_credential WHERE user_id = ? AND identity_type = ?",
                Integer.class, userId, identityType);
        if (exists != null && exists > 0) {
            jdbcTemplate.update(
                    "UPDATE user_credential SET phone = ?, password_hash = ? WHERE user_id = ? AND identity_type = ?",
                    phone, passwordHash, userId, identityType);
        } else {
            jdbcTemplate.update(
                    "INSERT INTO user_credential (user_id, identity_type, phone, password_hash) VALUES (?, ?, ?, ?)",
                    userId, identityType, phone, passwordHash);
        }
    }

    public record UserRow(Long id, String nickname, String avatarUrl) {
    }

    public record CredentialRow(Long userId, String phone, String passwordHash) {
    }
}
