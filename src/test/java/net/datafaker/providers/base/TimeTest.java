package net.datafaker.providers.base;

import com.google.errorprone.annotations.CanIgnoreReturnValue;
import net.datafaker.Faker;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.UnsupportedTemporalTypeException;
import java.util.regex.Pattern;

import static java.util.concurrent.TimeUnit.DAYS;
import static java.util.concurrent.TimeUnit.HOURS;
import static java.util.concurrent.TimeUnit.MINUTES;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class TimeTest {

    private static final Pattern RE_TIME_BETWEEN = Pattern.compile("[0-2][0-9]:[0-5][0-9]:[0-5][0-9]");
    private static final long SECONDS_IN_DAY = DAYS.toSeconds(1);
    private static final long SECONDS_IN_MINUTE = MINUTES.toSeconds(1);
    private final Faker faker = new Faker();

    @Test
    void testFutureTime() {
        for (int i = 0; i < 1000; i++) {
            long before = LocalTime.now().toNanoOfDay();
            long future = faker.time().future(1, ChronoUnit.SECONDS);
            long after = LocalTime.now().toNanoOfDay();
            assertThat(secondsBetween(before, future)).isBetween(0.0, 1.0 + secondsBetween(before, after));
        }
    }

    @Test
    void testFutureTimeWithMinimum() {
        for (int i = 0; i < 1000; i++) {
            long before = LocalTime.now().toNanoOfDay();
            long future = faker.time().future(5, 4, ChronoUnit.SECONDS);
            long after = LocalTime.now().toNanoOfDay();
            assertThat(secondsBetween(before, future)).isBetween(4.0, 5.0 + secondsBetween(before, after));
        }
    }

    @Test
    void testPastTimeWithMinimum() {
        for (int i = 0; i < 1000; i++) {
            long before = LocalTime.now().toNanoOfDay();
            long past = faker.time().past(5, 4, ChronoUnit.SECONDS);
            long after = LocalTime.now().toNanoOfDay();
            assertThat(secondsBetween(past, after)).isBetween(4.0, 5.0 + secondsBetween(before, after));
        }
    }

    @Test
    void testPastTime() {
        long before = LocalTime.now().toNanoOfDay();
        long past = faker.time().past(100, ChronoUnit.SECONDS);
        long after = LocalTime.now().toNanoOfDay();
        assertThat(secondsBetween(past, after)).isBetween(0.0, 100.0 + secondsBetween(before, after));
    }

    // Each window is 23 hours long. Whatever time it is now, a future window and the past window
    // with the same arguments can't both miss midnight.
    // hoursBetween counts forward from now, so 1 hour ago is 23.
    @RepeatedTest(100)
    void futureAndPastStayInWindowAcrossMidnight() {
        LocalTime now = LocalTime.now();

        assertThat(hoursBetween(now, faker.time().future(24, 1, ChronoUnit.HOURS))).isBetween(1.0, 24.0);
        assertThat(hoursBetween(now, faker.time().future(23, ChronoUnit.HOURS))).isBetween(0.0, 23.01);
        assertThat(hoursBetween(now, faker.time().past(24, 1, ChronoUnit.HOURS))).isBetween(0.0, 23.01);
        assertThat(hoursBetween(now, faker.time().past(23, ChronoUnit.HOURS))).isBetween(1.0, 24.0);
    }

    @ParameterizedTest
    @EnumSource(value = ChronoUnit.class, names = {"DAYS", "WEEKS", "MONTHS", "YEARS", "FOREVER"})
    void futureAndPastRejectDateUnits(ChronoUnit unit) {
        assertThatThrownBy(() -> faker.time().future(2, unit)).isInstanceOf(UnsupportedTemporalTypeException.class);
        assertThatThrownBy(() -> faker.time().future(2, 1, unit)).isInstanceOf(UnsupportedTemporalTypeException.class);
        assertThatThrownBy(() -> faker.time().past(2, unit)).isInstanceOf(UnsupportedTemporalTypeException.class);
        assertThatThrownBy(() -> faker.time().past(2, 1, unit)).isInstanceOf(UnsupportedTemporalTypeException.class);
    }

    private static double hoursBetween(LocalTime from, long toNanoOfDay) {
        return secondsBetween(from.toNanoOfDay(), toNanoOfDay) / HOURS.toSeconds(1);
    }

    // counts forward, also across midnight
    private static double secondsBetween(long fromNanoOfDay, long toNanoOfDay) {
        long nanos = LocalTime.ofNanoOfDay(fromNanoOfDay).until(LocalTime.ofNanoOfDay(toNanoOfDay), ChronoUnit.NANOS);
        return Math.floorMod(nanos, DAYS.toNanos(1)) / (double) SECONDS.toNanos(1);
    }

    @Test
    void testBetween() {
        LocalTime now = LocalTime.NOON;
        LocalTime then = now.plusSeconds(1);

        for (int i = 0; i < 1000; i++) {
            long time = faker.time().between(now, then);
            assertThat(LocalTime.ofNanoOfDay(time))
                .isBefore(then)
                .isAfter(now);
        }
    }

    @Test
    void testBetweenWithSameLocalTime() {
        LocalTime now = LocalTime.now();

        long time = faker.time().between(now, now);
        assertThat(LocalTime.ofNanoOfDay(time)).isEqualTo(now);
    }

    @Test
    void testBetweenThenLargerThanNow() {
        LocalTime now = LocalTime.NOON;
        LocalTime then = now.plusSeconds(1);
        assertThatThrownBy(() -> faker.time().between(then, now))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Invalid time range: the upper bound time (%s) is before the lower bound (%s)".formatted(now, then));
    }

    @RepeatedTest(10)
    void testBetweenWithMask() {
        String pattern = "HH:mm:ss";
        long moment = faker.random().nextLong(0, SECONDS_IN_DAY - SECONDS_IN_MINUTE);
        LocalTime now = LocalTime.ofSecondOfDay(moment);
        LocalTime then = now.plusMinutes(1);

        String result = faker.time().between(now, then, pattern);
        assertThat(result).matches(RE_TIME_BETWEEN);
        TemporalAccessor timeBetween = DateTimeFormatter.ofPattern(pattern).parse(result);
        assertThat(timeBetween.query(LocalTime::from)).isAfterOrEqualTo(now);
        assertThat(timeBetween.query(LocalTime::from)).isBeforeOrEqualTo(then);
    }

    @Test
    void futureWithMask() {
        String pattern = "mm:HH:ss";
        assertValidTime(faker.time().future(1, ChronoUnit.HOURS, pattern), pattern);
        assertValidTime(faker.time().future(20, 2, ChronoUnit.HOURS, pattern), pattern);
    }

    @Test
    void pastWithMask() {
        String pattern = "mm:HH:ss";
        assertValidTime(faker.time().past(1, ChronoUnit.MINUTES, pattern), pattern);
        assertValidTime(faker.time().past(20, 1, ChronoUnit.MILLIS, pattern), pattern);
    }

    private void assertValidTime(String date, String pattern) {
        assertThatCode(() -> parse(date, pattern)).doesNotThrowAnyException();
    }

    @CanIgnoreReturnValue
    private static LocalTime parse(String date, String pattern) {
        return DateTimeFormatter.ofPattern(pattern).parse(date).query(LocalTime::from);
    }
}
