import dev.skybloom.Celebrations;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Standalone tests for the celebration calendar. */
public final class CelebrationsTest {
    private static final ZoneId UTC = ZoneId.of("UTC");
    private static final ZoneId STOCKHOLM = ZoneId.of("Europe/Stockholm");
    private static final ZoneId AUCKLAND = ZoneId.of("Pacific/Auckland");
    private static final ZoneId LOS_ANGELES = ZoneId.of("America/Los_Angeles");
    private static final List<String> FAILED = new ArrayList<>();
    private static int executed;

    private interface Body {
        void run() throws Exception;
    }

    public static void main(String[] args) {
        test("Western Easter dates across years and Gregorian century rules", CelebrationsTest::easterDates);
        test("Easter rejects unsupported years", CelebrationsTest::easterYearBounds);
        test("Midsummer Eve is Friday within June 19..25", CelebrationsTest::midsummerEveDates);
        test("12-hour before/after edges are inclusive only at the edge", CelebrationsTest::twelveHourEdges);
        test("New Year is recognized from the previous December 31", CelebrationsTest::newYearAdjacentYear);
        test("Midsummer Eve wins the equal-distance June 24 tie", CelebrationsTest::coincidentCelebrations);
        test("Stockholm spring DST change on Easter Sunday", CelebrationsTest::stockholmSpringTransition);
        test("Stockholm autumn DST overlap and post-change holiday", CelebrationsTest::stockholmAutumnTransition);
        test("UTC uses local celebration time without daylight saving", CelebrationsTest::utcZone);
        test("Auckland local New Year across the UTC year boundary", CelebrationsTest::aucklandZone);
        test("Los Angeles local June 6 across the UTC date boundary", CelebrationsTest::losAngelesZone);
        test("ordinary day has no nearby celebration", CelebrationsTest::ordinaryDay);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    private static void test(String name, Body body) {
        executed++;
        try {
            body.run();
            System.out.println("PASS  " + name);
        } catch (Throwable failure) {
            FAILED.add(name);
            System.out.println("FAIL  " + name + "\n      " + failure);
            if (!(failure instanceof AssertionError)) {
                failure.printStackTrace(System.out);
            }
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void easterDates() {
        int[][] dates = {
            {1999, 4, 4},
            {2000, 4, 23},
            {2010, 4, 4},
            {2016, 3, 27},
            {2024, 3, 31},
            {2025, 4, 20},
            {2026, 4, 5},
            {2027, 3, 28},
            {2038, 4, 25},
            {2285, 3, 22}
        };
        for (int[] expected : dates) {
            LocalDate actual = Celebrations.easter(expected[0]);
            require(actual.equals(LocalDate.of(expected[0], expected[1], expected[2])),
                "Easter in " + expected[0] + " was " + actual);
        }
        System.out.println("      checked " + dates.length + " known Easter dates");
    }

    private static void easterYearBounds() {
        expectIllegalYear(1582);
        expectIllegalYear(10000);
        require(Celebrations.easter(1583).getYear() == 1583, "1583 should be the first supported year");
        require(Celebrations.easter(9999).getYear() == 9999, "9999 should be the last supported year");
    }

    private static void expectIllegalYear(int year) {
        try {
            Celebrations.easter(year);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Easter should reject year " + year);
    }

    private static void midsummerEveDates() {
        int[][] known = {
            {2022, 24}, {2023, 23}, {2024, 21}, {2025, 20}, {2026, 19}, {2027, 25}
        };
        for (int[] expected : known) {
            LocalDate actual = Celebrations.midsummerEve(expected[0]);
            require(actual.equals(LocalDate.of(expected[0], 6, expected[1])),
                "Midsummer Eve in " + expected[0] + " was " + actual);
        }
        for (int year = 2000; year <= 2040; year++) {
            LocalDate date = Celebrations.midsummerEve(year);
            require(date.getDayOfWeek() == DayOfWeek.FRIDAY,
                "Midsummer Eve in " + year + " was not Friday: " + date);
            require(date.getMonthValue() == 6 && date.getDayOfMonth() >= 19 && date.getDayOfMonth() <= 25,
                "Midsummer Eve outside June 19..25 in " + year + ": " + date);
        }
        System.out.println("      checked known dates and every year from 2000 through 2040");
    }

    private static void twelveHourEdges() {
        Instant newYear = Instant.parse("2026-01-01T00:00:00Z");
        expectKey(newYear.minusSeconds(12 * 60 * 60), UTC, "new_year");
        expectEmpty(newYear.minusSeconds(12 * 60 * 60 + 1), UTC);
        expectKey(newYear.plusSeconds(12 * 60 * 60), UTC, "new_year");
        expectEmpty(newYear.plusSeconds(12 * 60 * 60 + 1), UTC);
    }

    private static void newYearAdjacentYear() {
        Instant launch = ZonedDateTime.of(
            2025, 12, 31, 13, 0, 0, 0, UTC).toInstant();
        expectKey(launch, UTC, "new_year");
    }

    private static void coincidentCelebrations() {
        ZonedDateTime moment = ZonedDateTime.of(
            2022, 6, 24, 21, 0, 0, 0, UTC);
        expectKey(moment.toInstant(), UTC, "midsummer_eve");
    }

    private static void stockholmSpringTransition() {
        ZonedDateTime easter = ZonedDateTime.of(
            2024, 3, 31, 21, 0, 0, 0, STOCKHOLM);
        require(easter.getOffset().equals(ZoneOffset.ofHours(2)),
            "Stockholm should be on summer time on Easter Sunday: " + easter.getOffset());
        expectKey(easter.toInstant(), STOCKHOLM, "easter");
    }

    private static void stockholmAutumnTransition() {
        LocalDateTime overlap = LocalDateTime.of(2024, 10, 27, 2, 30);
        List<ZoneOffset> offsets = STOCKHOLM.getRules().getValidOffsets(overlap);
        require(offsets.size() == 2, "expected two valid offsets in the Stockholm autumn overlap");
        for (ZoneOffset offset : offsets) {
            expectEmpty(overlap.toInstant(offset), STOCKHOLM);
        }

        ZonedDateTime afterTransition = ZonedDateTime.of(
            2024, 11, 5, 21, 0, 0, 0, STOCKHOLM);
        require(afterTransition.getOffset().equals(ZoneOffset.ofHours(1)),
            "Stockholm should be on standard time after the October transition");
        expectKey(afterTransition.toInstant(), STOCKHOLM, "november_5");
    }

    private static void utcZone() {
        ZonedDateTime moment = ZonedDateTime.of(
            2025, 4, 30, 21, 0, 0, 0, UTC);
        expectKey(moment.toInstant(), UTC, "valborg");
    }

    private static void aucklandZone() {
        ZonedDateTime localNewYear = ZonedDateTime.of(
            2026, 1, 1, 0, 0, 0, 0, AUCKLAND);
        require(localNewYear.getYear() == 2026 && localNewYear.toInstant().atZone(UTC).getYear() == 2025,
            "Auckland New Year should fall in the previous UTC year");
        expectKey(localNewYear.toInstant(), AUCKLAND, "new_year");
    }

    private static void losAngelesZone() {
        ZonedDateTime localJuneSixth = ZonedDateTime.of(
            2026, 6, 6, 21, 0, 0, 0, LOS_ANGELES);
        require(localJuneSixth.getDayOfMonth() == 6 && localJuneSixth.toInstant().atZone(UTC).getDayOfMonth() == 7,
            "Los Angeles June 6 at 21:00 should fall on June 7 in UTC");
        expectKey(localJuneSixth.toInstant(), LOS_ANGELES, "june_6");
    }

    private static void ordinaryDay() {
        Instant launch = ZonedDateTime.of(
            2026, 2, 2, 12, 0, 0, 0, UTC).toInstant();
        expectEmpty(launch, UTC);
    }

    private static void expectKey(Instant launch, ZoneId zone, String key) {
        Optional<String> actual = Celebrations.near(launch, zone);
        require(actual.isPresent() && actual.get().equals(key),
            "expected " + key + " near " + launch + " in " + zone + ", got " + actual);
    }

    private static void expectEmpty(Instant launch, ZoneId zone) {
        Optional<String> actual = Celebrations.near(launch, zone);
        require(actual.isEmpty(),
            "expected no celebration near " + launch + " in " + zone + ", got " + actual);
    }

    private CelebrationsTest() {
    }
}
