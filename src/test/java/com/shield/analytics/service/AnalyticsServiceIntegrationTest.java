package com.shield.analytics.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import io.zonky.test.db.AutoConfigureEmbeddedDatabase;
import io.zonky.test.db.AutoConfigureEmbeddedDatabase.RefreshMode;

@SpringBootTest
@AutoConfigureEmbeddedDatabase(
        provider = AutoConfigureEmbeddedDatabase.DatabaseProvider.ZONKY,
        refresh = RefreshMode.AFTER_EACH_TEST_METHOD)
class AnalyticsServiceIntegrationTest {

    @Autowired
    private AnalyticsService service;

    @Test
    void repeatedLoginsFromSameUserCountOnce() {
        UUID user = UUID.randomUUID();
        service.recordLogin(user, Instant.parse("2026-07-20T08:00:00Z"));
        service.recordLogin(user, Instant.parse("2026-07-20T09:30:00Z"));
        service.recordLogin(user, Instant.parse("2026-07-20T23:00:00Z"));

        assertThat(service.getDailyUniqueUsers("2026-07-20")).isEqualTo(1);
        assertThat(service.getMonthlyUniqueUsers("2026-07")).isEqualTo(1);
    }

    @Test
    void differentUsersCountSeparately() {
        service.recordLogin(UUID.randomUUID(), Instant.parse("2026-07-20T08:00:00Z"));
        service.recordLogin(UUID.randomUUID(), Instant.parse("2026-07-20T08:05:00Z"));
        service.recordLogin(UUID.randomUUID(), Instant.parse("2026-07-20T08:10:00Z"));

        assertThat(service.getDailyUniqueUsers("2026-07-20")).isEqualTo(3);
        assertThat(service.getMonthlyUniqueUsers("2026-07")).isEqualTo(3);
    }

    @Test
    void loginsAcrossDayBoundaryLandOnCorrectDays() {
        UUID user = UUID.randomUUID();
        service.recordLogin(user, Instant.parse("2026-01-31T23:59:59Z"));
        service.recordLogin(user, Instant.parse("2026-02-01T00:00:01Z"));

        assertThat(service.getDailyUniqueUsers("2026-01-31")).isEqualTo(1);
        assertThat(service.getDailyUniqueUsers("2026-02-01")).isEqualTo(1);
        assertThat(service.getMonthlyUniqueUsers("2026-01")).isEqualTo(1);
        assertThat(service.getMonthlyUniqueUsers("2026-02")).isEqualTo(1);
    }

    @Test
    void userActiveOnManyDaysCountsOncePerMonth() {
        UUID user = UUID.randomUUID();
        service.recordLogin(user, Instant.parse("2026-07-01T10:00:00Z"));
        service.recordLogin(user, Instant.parse("2026-07-15T10:00:00Z"));
        service.recordLogin(user, Instant.parse("2026-07-31T10:00:00Z"));

        assertThat(service.getDailyUniqueUsers("2026-07-01")).isEqualTo(1);
        assertThat(service.getDailyUniqueUsers("2026-07-15")).isEqualTo(1);
        assertThat(service.getMonthlyUniqueUsers("2026-07")).isEqualTo(1);
    }

    @Test
    void periodWithNoActivityReturnsZero() {
        assertThat(service.getDailyUniqueUsers("2099-01-01")).isZero();
        assertThat(service.getMonthlyUniqueUsers("2099-01")).isZero();
    }
}
