package org.ghumighumi.app

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import org.json.JSONArray
import org.json.JSONException
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.CancellationException

/** Structural checks only: VALID does not mean the data, rights or review claims are trustworthy. */
internal enum class RegionPackStructureResult {
    VALID, UNREADABLE, INTEGRITY, METADATA, PLACES, REVIEWS, SAFETY_NOTES, SEARCH_UNAVAILABLE
}

/**
 * Internal read-only staging check. Invoke on an IO thread. It is not an authenticated catalogue,
 * complete pack verifier or a production acceptance gate, and is not connected to user flows.
 */
internal object RegionPackStructureValidator {
    private val requiredTopics = setOf("altitude", "night_driving", "monsoon", "permits")
    private class Invalid(val result: RegionPackStructureResult) : Exception()

    fun validate(file: File, area: RegionPackArea, today: LocalDate = LocalDate.now(ZoneOffset.UTC),
                 checkCancelled: () -> Unit = {}): RegionPackStructureResult {
        try {
            checkCancelled()
            if (!file.isFile || file.length() !in 1..RegionPackInstaller.MAX_PACK_BYTES) {
                return RegionPackStructureResult.UNREADABLE
            }
            SQLiteDatabase.openDatabase(file.path, null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use { db ->
                db.rawQuery("PRAGMA quick_check(1)", null).use { cursor ->
                    if (!cursor.moveToFirst() || cursor.getString(0) != "ok" || cursor.moveToNext()) {
                        throw Invalid(RegionPackStructureResult.INTEGRITY)
                    }
                }
                val metadata = mutableMapOf<String, String>()
                db.rawQuery("SELECT key, value FROM metadata", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        checkCancelled()
                        val key = cursor.getString(0) ?: throw Invalid(RegionPackStructureResult.METADATA)
                        val value = cursor.getString(1) ?: throw Invalid(RegionPackStructureResult.METADATA)
                        if (key.length > 128 || value.length > 1024 || metadata.size >= 64 || metadata.put(key, value) != null) {
                            throw Invalid(RegionPackStructureResult.METADATA)
                        }
                    }
                }
                if (metadata["area"] != area.label || metadata["source_format"] != "json-array-v1" ||
                    !validText(metadata["version"], 1024) || !RegionPackDates.notFuture(metadata["build_date"], today)) {
                    throw Invalid(RegionPackStructureResult.METADATA)
                }
                var places = 0
                db.rawQuery("SELECT id, name, category, lat, lon, district, source, updated_at FROM place", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        checkCancelled()
                        val name = cursor.getString(1)
                        val category = cursor.getString(2)
                        val district = cursor.getString(5)
                        val source = cursor.getString(6)
                        if (cursor.isNull(0) || cursor.getLong(0) <= 0 || !validText(name, 4096) ||
                            !validText(category, 4096) || !isNumber(cursor, 3) || !isNumber(cursor, 4) ||
                            district != area.label || !validText(source, 65536) ||
                            !RegionPackDates.notFuture(cursor.getString(7), today)) {
                            throw Invalid(RegionPackStructureResult.PLACES)
                        }
                        val lat = cursor.getDouble(3)
                        val lon = cursor.getDouble(4)
                        if (!lat.isFinite() || lat !in -90.0..90.0 || !lon.isFinite() || lon !in -180.0..180.0) {
                            throw Invalid(RegionPackStructureResult.PLACES)
                        }
                        try {
                            if (JSONArray(source!!).length() == 0) throw Invalid(RegionPackStructureResult.PLACES)
                        } catch (_: JSONException) { throw Invalid(RegionPackStructureResult.PLACES) }
                        places++
                    }
                }
                if (places == 0) throw Invalid(RegionPackStructureResult.PLACES)
                var reviewCount = 0
                val seenReviews = mutableSetOf<Long>()
                db.rawQuery("""SELECT c.place_id, c.checked_on, p.id FROM checked_place AS c
                    LEFT JOIN place AS p ON p.id = c.place_id""".trimIndent(), null).use { cursor ->
                    while (cursor.moveToNext()) {
                        checkCancelled()
                        if (cursor.isNull(0) || cursor.isNull(2) || !seenReviews.add(cursor.getLong(0)) ||
                            !RegionPackDates.notFuture(cursor.getString(1), today)) {
                            throw Invalid(RegionPackStructureResult.REVIEWS)
                        }
                        reviewCount++
                    }
                }
                if (reviewCount < 50) throw Invalid(RegionPackStructureResult.REVIEWS)
                val topics = mutableSetOf<String>()
                db.rawQuery("SELECT topic, text, reviewed_on FROM safety_note", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        checkCancelled()
                        val topic = cursor.getString(0)
                        if (!validText(topic, 128) || !topics.add(topic!!) || !validText(cursor.getString(1), 65536) ||
                            !RegionPackDates.currentSafetyReview(cursor.getString(2), today)) {
                            throw Invalid(RegionPackStructureResult.SAFETY_NOTES)
                        }
                    }
                }
                if (!topics.containsAll(requiredTopics)) throw Invalid(RegionPackStructureResult.SAFETY_NOTES)
                checkCancelled()
                // This checks that the table/FTS5 can be queried, not FTS index integrity or recall.
                try {
                    db.rawQuery("SELECT rowid FROM place_fts WHERE place_fts MATCH ? LIMIT 1", arrayOf("\"probe\""))
                        .use { it.moveToNext() }
                } catch (_: SQLiteException) { throw Invalid(RegionPackStructureResult.SEARCH_UNAVAILABLE) }
            }
            return RegionPackStructureResult.VALID
        } catch (failure: Invalid) {
            return failure.result
        } catch (_: SQLiteException) {
            return RegionPackStructureResult.UNREADABLE
        } catch (_: SecurityException) {
            return RegionPackStructureResult.UNREADABLE
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IllegalStateException) {
            return RegionPackStructureResult.UNREADABLE
        }
    }

    private fun isNumber(cursor: Cursor, index: Int): Boolean =
        cursor.getType(index) == Cursor.FIELD_TYPE_INTEGER || cursor.getType(index) == Cursor.FIELD_TYPE_FLOAT

    private fun validText(value: String?, max: Int): Boolean =
        value != null && value.length <= max && value.isNotBlank() && '\u0000' !in value
}
