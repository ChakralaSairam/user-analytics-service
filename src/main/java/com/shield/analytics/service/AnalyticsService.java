package com.shield.analytics.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shield.analytics.repository.LoginRepository;
import com.shield.analytics.support.TimeBuckets;

@Service
public class AnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);

    private final LoginRepository repository;

    public AnalyticsService(LoginRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void recordLogin(UUID userId, Instant loginTime) {
        LocalDate day = TimeBuckets.activityDate(loginTime);
        LocalDate month = TimeBuckets.activityMonth(loginTime);

        repository.insertLogin(userId, loginTime);
        boolean firstToday = repository.markDailyActive(day, userId);
        boolean firstThisMonth = repository.markMonthlyActive(month, userId);

        log.info("Login recorded: user={} loginTime={} day={} month={} newForDay={} newForMonth={}",
                userId, loginTime, day, month, firstToday, firstThisMonth);
    }

    @Transactional(readOnly = true)
    public long getDailyUniqueUsers(String date) {
        LocalDate day = TimeBuckets.parseDate(date);
        long count = repository.countDailyUniqueUsers(day);
        log.info("Daily unique users: date={} count={}", day, count);
        return count;
    }

    @Transactional(readOnly = true)
    public long getMonthlyUniqueUsers(String month) {
        LocalDate monthStart = TimeBuckets.parseMonthStart(month);
        long count = repository.countMonthlyUniqueUsers(monthStart);
        log.info("Monthly unique users: month={} count={}", monthStart, count);
        return count;
    }
}
