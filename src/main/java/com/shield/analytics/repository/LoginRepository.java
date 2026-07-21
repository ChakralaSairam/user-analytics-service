package com.shield.analytics.repository;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class LoginRepository {

    private final JdbcTemplate jdbc;

    public LoginRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insertLogin(UUID userId, Instant loginTime) {
        jdbc.update("INSERT INTO user_logins (user_id, login_time) VALUES (?, ?)",
                userId, Timestamp.from(loginTime));
    }

    public boolean markDailyActive(LocalDate day, UUID userId) {
        int rows = jdbc.update("INSERT INTO user_daily_activity (activity_date, user_id) VALUES (?, ?) "
                        + "ON CONFLICT (activity_date, user_id) DO NOTHING",
                Date.valueOf(day), userId);
        return rows > 0;
    }

    public boolean markMonthlyActive(LocalDate month, UUID userId) {
        int rows = jdbc.update("INSERT INTO user_monthly_activity (activity_month, user_id) VALUES (?, ?) "
                        + "ON CONFLICT (activity_month, user_id) DO NOTHING",
                Date.valueOf(month), userId);
        return rows > 0;
    }

    public long countDailyUniqueUsers(LocalDate day) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_daily_activity WHERE activity_date = ?",
                Long.class, Date.valueOf(day));
        return count == null ? 0L : count;
    }

    public long countMonthlyUniqueUsers(LocalDate month) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_monthly_activity WHERE activity_month = ?",
                Long.class, Date.valueOf(month));
        return count == null ? 0L : count;
    }
}
