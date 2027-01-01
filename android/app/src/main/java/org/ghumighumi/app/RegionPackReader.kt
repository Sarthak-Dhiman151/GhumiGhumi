package org.ghumighumi.app

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import java.io.File

/** Raw, untrusted search data. This must not be shown as verified or used as model evidence. */
internal data class RegionPackPlace(
    val id: Long,
    val name: String,
    val nameHi: String?,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val area: String,
    val summary: String?,
    val sourceJson: String,
    val updatedAt: String,
)

internal sealed interface RegionPackSearchResult {
    data class Matches(val places: List<RegionPackPlace>) : RegionPackSearchResult
    data object InvalidQuery : RegionPackSearchResult
    // Includes missing/invalid file, unsupported FTS5, incompatible schema and read errors.
    data object Unavailable : RegionPackSearchResult
}

/**
 * Read-only search experiment for the pack builder's SQLite schema. Call off the UI
 * thread. A successful search is NOT pack verification, installation, a relevance
 * threshold, or evidence of review/licence compliance. This is not wired to the UI
 * or inference. Never use arbitrary external paths in a production installer.
 */
internal object RegionPackReader {
    private const val MAX_RESULTS = 5
    private val areas = setOf("Kullu-Manali", "Shimla", "Rishikesh")

    fun search(file: File, area: String, input: String): RegionPackSearchResult {
        val match = RegionPackQuery.literalMatch(input) ?: return RegionPackSearchResult.InvalidQuery
        if (area !in areas) return RegionPackSearchResult.Unavailable
        return try {
            if (!file.isFile) return RegionPackSearchResult.Unavailable
            SQLiteDatabase.openDatabase(file.absolutePath, null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use databaseUse@ { database ->
                val metadata = database.rawQuery(
                    "SELECT key, value FROM metadata WHERE key IN ('area', 'source_format')", null
                ).use metadataCursor@ { cursor ->
                    val values = mutableMapOf<String, String>()
                    while (cursor.moveToNext()) {
                        val key = cursor.getString(0) ?: return@metadataCursor null
                        val value = cursor.getString(1) ?: return@metadataCursor null
                        if (values.put(key, value) != null) return@metadataCursor null
                    }
                    values
                }
                if (metadata == null || metadata["area"] != area || metadata["source_format"] != "json-array-v1") {
                    return@databaseUse RegionPackSearchResult.Unavailable
                }
                val places = mutableListOf<RegionPackPlace>()
                database.rawQuery(
                    """SELECT p.id, p.name, p.name_hi, p.category, p.lat, p.lon, p.district,
                              p.summary, p.source, p.updated_at
                       FROM place_fts JOIN place AS p ON p.id = place_fts.rowid
                       WHERE place_fts MATCH ? AND p.district = ?
                       ORDER BY bm25(place_fts), p.id LIMIT ?""".trimIndent(),
                    arrayOf(match, area, MAX_RESULTS.toString())
                ).use searchCursor@ { cursor ->
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(1)
                        val category = cursor.getString(3)
                        val source = cursor.getString(8)
                        val updated = cursor.getString(9)
                        if (name.isNullOrBlank() || category.isNullOrBlank() || source.isNullOrBlank() ||
                            updated.isNullOrBlank() || cursor.isNull(4) || cursor.isNull(5)) {
                            return@searchCursor RegionPackSearchResult.Unavailable
                        }
                        val lat = cursor.getDouble(4)
                        val lon = cursor.getDouble(5)
                        if (!lat.isFinite() || lat !in -90.0..90.0 || !lon.isFinite() || lon !in -180.0..180.0) {
                            return@searchCursor RegionPackSearchResult.Unavailable
                        }
                        places.add(RegionPackPlace(cursor.getLong(0), name, cursor.getString(2), category,
                            lat, lon, area, cursor.getString(7), source, updated))
                    }
                    RegionPackSearchResult.Matches(places)
                }
            }
        } catch (_: SQLiteException) {
            RegionPackSearchResult.Unavailable
        } catch (_: SecurityException) {
            RegionPackSearchResult.Unavailable
        } catch (_: IllegalStateException) {
            RegionPackSearchResult.Unavailable
        }
    }
}
