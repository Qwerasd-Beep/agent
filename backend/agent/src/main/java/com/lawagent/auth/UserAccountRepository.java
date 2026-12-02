package com.lawagent.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class UserAccountRepository {

    private static final RowMapper<UserAccount> ROW_MAPPER = (resultSet, rowNum) -> new UserAccount(
            resultSet.getObject("id", UUID.class),
            resultSet.getString("username"),
            resultSet.getString("password_hash"),
            resultSet.getString("display_name"),
            UserAccount.Role.valueOf(resultSet.getString("role")),
            resultSet.getBoolean("enabled"),
            resultSet.getTimestamp("created_at").toInstant(),
            resultSet.getTimestamp("updated_at").toInstant()
    );

    private final JdbcTemplate jdbcTemplate;

    public UserAccountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<UserAccount> findByUsername(String username) {
        List<UserAccount> users = jdbcTemplate.query("""
                SELECT id, username, password_hash, display_name, role, enabled, created_at, updated_at
                FROM law_users WHERE LOWER(username) = LOWER(?)
                """, ROW_MAPPER, username);
        return users.stream().findFirst();
    }

    public Optional<UserAccount> findById(UUID id) {
        List<UserAccount> users = jdbcTemplate.query("""
                SELECT id, username, password_hash, display_name, role, enabled, created_at, updated_at
                FROM law_users WHERE id = ?
                """, ROW_MAPPER, id);
        return users.stream().findFirst();
    }

    public UserAccount create(String username, String passwordHash, String displayName, UserAccount.Role role) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO law_users(id, username, password_hash, display_name, role, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, TRUE, ?, ?)
                """, id, username, passwordHash, displayName, role.name(),
                Timestamp.from(now), Timestamp.from(now));
        return new UserAccount(id, username, passwordHash, displayName, role, true, now, now);
    }
}
