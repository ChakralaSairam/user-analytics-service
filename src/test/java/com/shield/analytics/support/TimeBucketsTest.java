package com.shield.analytics.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.shield.analytics.error.InvalidRequestException;

class TimeBucketsTest {

    @Test
    void bucketsInUtc() {
        Instant t = Instant.parse("2026-07-20T14:30:00Z");
        assertThat(TimeBuckets.activityDate(t)).isEqualTo(LocalDate.of(2026, 7, 20));
        assertThat(TimeBuckets.activityMonth(t)).isEqualTo(LocalDate.of(2026, 7, 1));
    }

    @Test
    void splitsOnDayBoundary() {
        assertThat(TimeBuckets.activityDate(Instant.parse("2026-01-31T23:59:59Z")))
                .isEqualTo(LocalDate.of(2026, 1, 31));
        assertThat(TimeBuckets.activityDate(Instant.parse("2026-02-01T00:00:01Z")))
                .isEqualTo(LocalDate.of(2026, 2, 1));
    }

    @Test
    void splitsOnMonthBoundary() {
        assertThat(TimeBuckets.activityMonth(Instant.parse("2026-01-31T23:59:59Z")))
                .isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(TimeBuckets.activityMonth(Instant.parse("2026-02-01T00:00:01Z")))
                .isEqualTo(LocalDate.of(2026, 2, 1));
    }

    @Test
    void parsesValidDatesAndRejectsInvalid() {
        assertThat(TimeBuckets.parseDate("2026-07-20")).isEqualTo(LocalDate.of(2026, 7, 20));
        assertThat(TimeBuckets.parseDate("2024-02-29")).isEqualTo(LocalDate.of(2024, 2, 29));

        assertThatThrownBy(() -> TimeBuckets.parseDate("2026-02-29"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> TimeBuckets.parseDate("2026-13-01"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> TimeBuckets.parseDate("2026/07/20"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> TimeBuckets.parseDate(" "))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void parsesMonthToFirstDay() {
        assertThat(TimeBuckets.parseMonthStart("2026-07")).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThatThrownBy(() -> TimeBuckets.parseMonthStart("2026-13"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> TimeBuckets.parseMonthStart("2026-07-20"))
                .isInstanceOf(InvalidRequestException.class);
    }
}
