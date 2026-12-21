package dev.skybloom;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

/**
 * Finds local celebration moments for the hidden advancement.
 *
 * <p>Celebrations are New Year's Day at 00:00 ({@code new_year}); March 17 at 21:00
 * ({@code march_17}); Western Easter Sunday at 21:00 ({@code easter}); April 30 at
 * 21:00 ({@code valborg}); May 17 at 21:00 ({@code may_17}); June 6 at 21:00
 * ({@code june_6}); Swedish Midsummer Eve, the Friday from June 19 through 25, at
 * 21:00 ({@code midsummer_eve}); June 24 at 21:00 ({@code june_24}); July 1,
 * July 4, July 14, August 1, September 16, and November 5 at 21:00
 * ({@code july_1}, {@code july_4}, {@code july_14}, {@code august_1},
 * {@code september_16}, and {@code november_5}).
 */
public final class Celebrations {
    private static final LocalTime CELEBRATION_TIME = LocalTime.of(21, 0);
    private static final LocalTime NEW_YEAR_TIME = LocalTime.MIDNIGHT;
    private static final Duration WINDOW = Duration.ofHours(12);

    /**
     * Returns the nearest celebration no more than 12 elapsed hours from the launch.
     * Moments are resolved in {@code zone} before comparing their instants. If two
     * moments are equally near, calendar order is stable; Midsummer Eve precedes June 24.
     */
    public static Optional<String> near(Instant launch, ZoneId zone) {
        if (launch == null) {
            throw new NullPointerException("launch");
        }
        if (zone == null) {
            throw new NullPointerException("zone");
        }

        int launchYear = launch.atZone(zone).getYear();
        int firstYear = Math.max(LocalDate.MIN.getYear(), launchYear - 1);
        int lastYear = Math.min(LocalDate.MAX.getYear(), launchYear + 1);
        Match match = new Match();

        for (int year = firstYear; year <= lastYear; year++) {
            match.consider("new_year", LocalDate.of(year, 1, 1), NEW_YEAR_TIME, zone, launch);
            match.consider("march_17", LocalDate.of(year, 3, 17), CELEBRATION_TIME, zone, launch);
            if (year >= 1583 && year <= 9999) {
                match.consider("easter", easter(year), CELEBRATION_TIME, zone, launch);
            }
            match.consider("valborg", LocalDate.of(year, 4, 30), CELEBRATION_TIME, zone, launch);
            match.consider("may_17", LocalDate.of(year, 5, 17), CELEBRATION_TIME, zone, launch);
            match.consider("june_6", LocalDate.of(year, 6, 6), CELEBRATION_TIME, zone, launch);
            match.consider("midsummer_eve", midsummerEve(year), CELEBRATION_TIME, zone, launch);
            match.consider("june_24", LocalDate.of(year, 6, 24), CELEBRATION_TIME, zone, launch);
            match.consider("july_1", LocalDate.of(year, 7, 1), CELEBRATION_TIME, zone, launch);
            match.consider("july_4", LocalDate.of(year, 7, 4), CELEBRATION_TIME, zone, launch);
            match.consider("july_14", LocalDate.of(year, 7, 14), CELEBRATION_TIME, zone, launch);
            match.consider("august_1", LocalDate.of(year, 8, 1), CELEBRATION_TIME, zone, launch);
            match.consider("september_16", LocalDate.of(year, 9, 16), CELEBRATION_TIME, zone, launch);
            match.consider("november_5", LocalDate.of(year, 11, 5), CELEBRATION_TIME, zone, launch);
        }
        return Optional.ofNullable(match.key);
    }

    /**
     * Returns Western Easter Sunday using the anonymous Gregorian algorithm.
     *
     * @throws IllegalArgumentException if {@code year} is outside 1583..9999
     */
    public static LocalDate easter(int year) {
        if (year < 1583 || year > 9999) {
            throw new IllegalArgumentException("year must be in 1583..9999: " + year);
        }

        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int value = h + l - 7 * m + 114;
        int month = value / 31;
        int day = value % 31 + 1;
        return LocalDate.of(year, month, day);
    }

    /** Returns the Friday in June 19..25 for the supplied year. */
    public static LocalDate midsummerEve(int year) {
        LocalDate date = LocalDate.of(year, 6, 19);
        while (date.getDayOfWeek() != java.time.DayOfWeek.FRIDAY) {
            date = date.plusDays(1);
        }
        return date;
    }

    private static final class Match {
        private String key;
        private Duration distance;

        private void consider(String candidateKey, LocalDate date, LocalTime time, ZoneId zone, Instant launch) {
            Instant moment = ZonedDateTime.of(date, time, zone).toInstant();
            Duration candidateDistance = Duration.between(moment, launch);
            if (candidateDistance.isNegative()) {
                candidateDistance = candidateDistance.negated();
            }
            if (candidateDistance.compareTo(WINDOW) <= 0
                && (distance == null || candidateDistance.compareTo(distance) < 0)) {
                key = candidateKey;
                distance = candidateDistance;
            }
        }
    }

    private Celebrations() {
    }
}
