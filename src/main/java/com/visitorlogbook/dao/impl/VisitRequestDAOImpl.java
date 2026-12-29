package com.visitorlogbook.dao.impl;

import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Repository;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import com.visitorlogbook.dao.VisitRequestDAO;
import com.visitorlogbook.model.VisitRequest;

@Repository
public class VisitRequestDAOImpl implements VisitRequestDAO {

    private final JdbcTemplate jdbcTemplate;

    public VisitRequestDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Java 21 + Spring Boot 3.5 compatible
     * Fully warning-free RowMapper
     */
    private final @NonNull RowMapper<VisitRequest> mapper =
            (@NonNull ResultSet rs, int rowNum) -> {
                VisitRequest r = new VisitRequest();

                r.setId(rs.getLong("id"));
                r.setVisitorId(rs.getLong("visitor_id"));
                r.setVisitorName(rs.getString("visitor_name"));

                Object hid = rs.getObject("host_id");
                if (hid != null) {
                    r.setHostId(((Number) hid).longValue());
                }

                r.setHostName(rs.getString("host_name"));
                r.setPurpose(rs.getString("purpose"));

                if (rs.getDate("visit_date") != null) {
                    r.setVisitDate(rs.getDate("visit_date").toLocalDate());
                }

                r.setStatus(rs.getString("status"));
                r.setRejectionReason(rs.getString("rejection_reason"));

                if (rs.getTimestamp("check_in") != null) {
                    r.setCheckIn(rs.getTimestamp("check_in").toLocalDateTime());
                }

                if (rs.getTimestamp("check_out") != null) {
                    r.setCheckOut(rs.getTimestamp("check_out").toLocalDateTime());
                }

                Object dur = rs.getObject("duration_minutes");
                if (dur != null) {
                    r.setDurationMinutes(((Number) dur).longValue());
                }

                if (rs.getTimestamp("created_at") != null) {
                    r.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                }

                return r;
            };

    @Override
    public List<VisitRequest> findAll() {
        return jdbcTemplate.query(
                "SELECT * FROM visit_requests ORDER BY created_at DESC",
                mapper
        );
    }

    @Override
    public VisitRequest findById(Long id) {
        List<VisitRequest> list = jdbcTemplate.query(
                "SELECT * FROM visit_requests WHERE id=?",
                mapper,
                id
        );
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<VisitRequest> findByVisitorId(Long id) {
        return jdbcTemplate.query(
                "SELECT * FROM visit_requests WHERE visitor_id=? ORDER BY created_at DESC",
                mapper,
                id
        );
    }

    @Override
    public List<VisitRequest> findByVisitorId(Long id, int limit) {
        return jdbcTemplate.query(
                "SELECT * FROM visit_requests WHERE visitor_id=? ORDER BY created_at DESC LIMIT ?",
                mapper,
                id,
                limit
        );
    }

    @Override
    public List<VisitRequest> findByHostId(Long id) {
        return jdbcTemplate.query(
                "SELECT * FROM visit_requests WHERE host_id=? ORDER BY created_at DESC",
                mapper,
                id
        );
    }

    @Override
    public List<VisitRequest> findByHostId(Long id, int limit) {
        return jdbcTemplate.query(
                "SELECT * FROM visit_requests WHERE host_id=? ORDER BY created_at DESC LIMIT ?",
                mapper,
                id,
                limit
        );
    }

    @Override
    public List<VisitRequest> findByStatus(String status) {
        return jdbcTemplate.query(
                "SELECT * FROM visit_requests WHERE status=? ORDER BY created_at DESC",
                mapper,
                status
        );
    }

    @Override
    public List<VisitRequest> findFiltered(LocalDate from, LocalDate to, String status) {
        return findFiltered(from, to, status, (Integer) null);
    }

    @Override
    public List<VisitRequest> findFiltered(LocalDate from, LocalDate to, String status, int limit) {
        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException("Result limit must be between 1 and 100.");
        }
        return findFiltered(from, to, status, Integer.valueOf(limit));
    }

    private List<VisitRequest> findFiltered(LocalDate from, LocalDate to, String status, Integer limit) {
        StringBuilder sqlBuilder =
                new StringBuilder("SELECT * FROM visit_requests WHERE 1=1");

        List<Object> params = new ArrayList<>();

        if (from != null) {
            sqlBuilder.append(" AND DATE(created_at) >= ?");
            params.add(from);
        }

        if (to != null) {
            sqlBuilder.append(" AND DATE(created_at) <= ?");
            params.add(to);
        }

        if (status != null && !status.isBlank()) {
            sqlBuilder.append(" AND status = ?");
            params.add(status);
        }

        sqlBuilder.append(" ORDER BY created_at DESC");
        if (limit != null) {
            sqlBuilder.append(" LIMIT ?");
            params.add(limit);
        }

        return jdbcTemplate.query(
                Objects.requireNonNull(sqlBuilder.toString()), 
                mapper, 
                params.toArray()
        );
    }

    @Override
    public List<VisitRequest> findRecent(int limit) {
        return jdbcTemplate.query(
                "SELECT * FROM visit_requests ORDER BY created_at DESC LIMIT ?",
                mapper,
                limit
        );
    }

    @Override
    public VisitRequest save(VisitRequest r) {
        LocalDateTime now = LocalDateTime.now();
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            var statement = connection.prepareStatement("""
                    INSERT INTO visit_requests
                    (visitor_id, visitor_name, host_id, host_name, purpose, visit_date, status, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, r.getVisitorId());
            statement.setString(2, r.getVisitorName());
            statement.setLong(3, r.getHostId());
            statement.setString(4, r.getHostName());
            statement.setString(5, r.getPurpose());
            statement.setObject(6, r.getVisitDate());
            statement.setString(7, "PENDING");
            statement.setObject(8, now);
            return statement;
        }, keyHolder);
        Object key = keyHolder.getKeys().entrySet().stream()
                .filter(entry -> "id".equalsIgnoreCase(entry.getKey()))
                .map(java.util.Map.Entry::getValue)
                .findFirst()
                .orElse(null);
        if (!(key instanceof Number generatedId)) {
            throw new IllegalStateException("The database did not return a visit request identifier.");
        }
        r.setId(generatedId.longValue());
        r.setStatus("PENDING");
        r.setCreatedAt(now);
        return r;
    }

    @Override
    public boolean updateStatus(Long id, Long hostId, String expectedStatus, String status, String reason) {
        return jdbcTemplate.update(
                "UPDATE visit_requests SET status=?, rejection_reason=? WHERE id=? AND host_id=? AND status=?",
                status,
                reason,
                id,
                hostId,
                expectedStatus
        ) == 1;
    }

    @Override
    public boolean updateCheckIn(Long id, Long visitorId) {
        String sql = "UPDATE visit_requests SET status='CHECKED_IN', check_in=? WHERE id=? AND status='APPROVED'";
        if (visitorId != null) {
            sql += " AND visitor_id=?";
            return jdbcTemplate.update(sql, LocalDateTime.now(), id, visitorId) == 1;
        }
        return jdbcTemplate.update(sql, LocalDateTime.now(), id) == 1;
    }

    @Override
    public boolean updateCheckOut(Long id, Long visitorId) {
        String sql = """
                UPDATE visit_requests
                SET status='CHECKED_OUT',
                    check_out=?,
                    duration_minutes=TIMESTAMPDIFF(MINUTE, check_in, ?)
                WHERE id=? AND status='CHECKED_IN'
                """;
        LocalDateTime now = LocalDateTime.now();
        if (visitorId != null) {
            sql += " AND visitor_id=?";
            return jdbcTemplate.update(sql, now, now, id, visitorId) == 1;
        }
        return jdbcTemplate.update(sql, now, now, id) == 1;
    }

    @Override
    public long countByStatus(String status) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM visit_requests WHERE status=?",
                Long.class,
                status
        );
        return count != null ? count : 0L;
    }

    @Override
    public long countByDate(LocalDate date) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM visit_requests WHERE DATE(created_at)=?",
                Long.class,
                date
        );
        return count != null ? count : 0L;
    }
}