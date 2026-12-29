package com.visitorlogbook.dao.impl;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Repository;

import com.visitorlogbook.dao.UserDAO;
import com.visitorlogbook.model.User;

@Repository
public class UserDAOImpl implements UserDAO {

    private final JdbcTemplate jdbcTemplate;

    public UserDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final @NonNull RowMapper<User> mapper =
            (@NonNull ResultSet rs, int rowNum) -> {
                User u = new User();

                u.setId(rs.getLong("id"));
                u.setName(rs.getString("name"));
                u.setEmail(rs.getString("email"));
                u.setPassword(rs.getString("password"));
                u.setRole(rs.getString("role"));
                u.setActive(rs.getBoolean("active"));

                if (rs.getTimestamp("created_at") != null) {
                    u.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                }

                return u;
            };

    @Override
    public List<User> findAll() {
        return jdbcTemplate.query(
                "SELECT * FROM users ORDER BY created_at DESC",
                mapper
        );
    }

    @Override
    public User findById(Long id) {
        List<User> users = jdbcTemplate.query(
                "SELECT * FROM users WHERE id=?",
                mapper,
                id
        );
        return users.isEmpty() ? null : users.get(0);
    }

    @Override
    public User findByEmail(String email) {
        List<User> users = jdbcTemplate.query(
                "SELECT * FROM users WHERE email=?",
                mapper,
                email
        );
        return users.isEmpty() ? null : users.get(0);
    }

    @Override
    public List<User> findByRole(String role) {
        return jdbcTemplate.query(
                "SELECT * FROM users WHERE role=? ORDER BY name",
                mapper,
                role
        );
    }

    @Override
    public void save(User u) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        PreparedStatementCreator statementCreator = connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO users (name,email,password,role,active) VALUES (?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, u.getName());
            statement.setString(2, u.getEmail());
            statement.setString(3, u.getPassword());
            statement.setString(4, u.getRole());
            statement.setBoolean(5, u.isActive());
            return statement;
        };
        jdbcTemplate.update(statementCreator, keyHolder);
        Object key = keyHolder.getKeys().entrySet().stream()
                .filter(entry -> "id".equalsIgnoreCase(entry.getKey()))
                .map(java.util.Map.Entry::getValue)
                .findFirst()
                .orElse(null);
        if (!(key instanceof Number generatedId)) {
            throw new IllegalStateException("The database did not return a user identifier.");
        }
        u.setId(generatedId.longValue());
    }

    @Override
    public void update(User u) {
        jdbcTemplate.update(
                "UPDATE users SET name=?,email=?,password=COALESCE(?, password),role=?,active=? WHERE id=?",
                u.getName(),
                u.getEmail(),
                u.getPassword(),
                u.getRole(),
                u.isActive(),
                u.getId()
        );
    }

    @Override
    public void updatePassword(Long id, String encodedPassword) {
        jdbcTemplate.update("UPDATE users SET password=? WHERE id=?", encodedPassword, id);
    }

    @Override
    public void delete(Long id) {
        jdbcTemplate.update("DELETE FROM users WHERE id=?", id);
    }

    @Override
    public void toggleStatus(Long id) {
        jdbcTemplate.update("UPDATE users SET active = NOT active WHERE id=?", id);
    }

    @Override
    public long countByRole(String role) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE role=?",
                Long.class,
                role
        );
        return count != null ? count : 0L;
    }
}