package org.ghumighumi.app

import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Calendar dates are strict ISO dates, not a claim that a review actually took place. */
internal object RegionPackDates {
    fun notFuture(value: String?, today: LocalDate): Boolean {
        val date = parse(value) ?: return false
        return !date.isAfter(today)
    }

    fun currentSafetyReview(value: String?, today: LocalDate): Boolean {
        val date = parse(value) ?: return false
        return !date.isBefore(today.minusMonths(6)) && !date.isAfter(today)
    }

    private fun parse(value: String?): LocalDate? {
        if (value == null || !value.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) return null
        return try { LocalDate.parse(value).takeIf { it.toString() == value } }
        catch (_: DateTimeParseException) { null }
    }
}
