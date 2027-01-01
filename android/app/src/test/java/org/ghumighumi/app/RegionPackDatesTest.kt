package org.ghumighumi.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class RegionPackDatesTest {
    @Test fun reviewFreshnessUsesUtcCalendarMonthsIncludingLeapDay() {
        val today = LocalDate.of(2024, 8, 31)
        assertTrue(RegionPackDates.currentSafetyReview("2024-02-29", today))
        assertFalse(RegionPackDates.currentSafetyReview("2024-02-28", today))
        assertFalse(RegionPackDates.currentSafetyReview("2024-09-01", today))
        assertTrue(RegionPackDates.currentSafetyReview("2024-08-31", today))
    }
    @Test fun invalidFutureOrNoncanonicalDatesAreRejected() {
        val today = LocalDate.of(2025, 4, 1)
        for (date in listOf(null, "", "2025-2-01", "2025-02-30", "20250401", "2025-04-02")) {
            assertFalse(RegionPackDates.notFuture(date, today))
            assertFalse(RegionPackDates.currentSafetyReview(date, today))
        }
        assertTrue(RegionPackDates.notFuture("2023-01-01", today))
        assertFalse(RegionPackDates.currentSafetyReview("2023-01-01", today))
    }
}
