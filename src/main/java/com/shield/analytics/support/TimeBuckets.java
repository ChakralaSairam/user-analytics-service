package com.shield.analytics.support;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

import com.shield.analytics.error.InvalidRequestException;

public final class TimeBuckets {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    private static final DateTimeFormatter MONTH_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM").withResolverStyle(ResolverStyle.STRICT);

    private TimeBuckets() {
    }

    public static LocalDate activityDate(Instant loginTime) {
        return loginTime.atZone(ZoneOffset.UTC).toLocalDate();
    }

    public static LocalDate activityMonth(Instant loginTime) {
        return activityDate(loginTime).withDayOfMonth(1);
    }

    public static LocalDate parseDate(String date) {
        requireText(date, "date");
        try {
            return LocalDate.parse(date.trim(), DATE_FORMAT);
        } catch (DateTimeParseException e) {
            throw new InvalidRequestException("Invalid 'date', expected format yyyy-MM-dd: " + date, e);
        }
    }

    public static LocalDate parseMonthStart(String month) {
        requireText(month, "month");
        try {
            return YearMonth.parse(month.trim(), MONTH_FORMAT).atDay(1);
        } catch (DateTimeParseException e) {
            throw new InvalidRequestException("Invalid 'month', expected format yyyy-MM: " + month, e);
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidRequestException("'" + field + "' must not be empty");
        }
    }
}
