package org.ghumighumi.app

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate

/** Synthetic fixtures model the pack schema; none are real places or evidence of review. */
@RunWith(AndroidJUnit4::class)
class RegionPackStructureValidatorTest {
    private lateinit var directory: File
    private lateinit var fixture: File
    private val area = RegionPackArea.KULLU_MANALI
    private val today = LocalDate.of(2025, 4, 1)

    @Before fun setUp() {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        directory = createTempDir(prefix = "pack-structure-", directory = cache)
        fixture = File(directory, "candidate.sqlite")
    }
    @After fun tearDown() { directory.deleteRecursively() }

    private fun fixture(includeFts: Boolean = true): Boolean {
        var ftsAvailable = false
        SQLiteDatabase.openOrCreateDatabase(fixture, null).use { db ->
            db.execSQL("CREATE TABLE metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            db.execSQL("INSERT INTO metadata VALUES ('area','Kullu-Manali'), ('version','fixture'), ('build_date','2025-04-01'), ('source_format','json-array-v1')")
            db.execSQL("CREATE TABLE place (id INTEGER PRIMARY KEY, name TEXT, name_hi TEXT, category TEXT, lat REAL, lon REAL, district TEXT, summary TEXT, tips TEXT, source TEXT, updated_at TEXT)")
            db.execSQL("CREATE TABLE checked_place (place_id INTEGER PRIMARY KEY, checked_on TEXT)")
            db.execSQL("CREATE TABLE safety_note (id INTEGER PRIMARY KEY, topic TEXT, text TEXT, reviewed_on TEXT)")
            if (includeFts) try {
                db.execSQL("CREATE VIRTUAL TABLE place_fts USING fts5(name, name_hi, summary, tips, content='place', content_rowid='id')")
                ftsAvailable = true
            } catch (_: SQLiteException) { /* Device SQLite may not support FTS5. */ }
            for (id in 1..50) {
                db.execSQL("INSERT INTO place VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    arrayOf(id, "Synthetic $id", null, "test", 1.0, 2.0, area.label, null, null,
                        "[{\"type\":\"synthetic\"}]", "2025-03-01"))
                db.execSQL("INSERT INTO checked_place VALUES (?, ?)", arrayOf(id, "2025-03-01"))
                if (ftsAvailable) db.execSQL("INSERT INTO place_fts(rowid, name) VALUES (?, ?)", arrayOf(id, "Synthetic $id"))
            }
            listOf("altitude", "night_driving", "monsoon", "permits").forEach { topic ->
                db.execSQL("INSERT INTO safety_note(topic, text, reviewed_on) VALUES (?, ?, ?)",
                    arrayOf(topic, "Synthetic note; not advice.", "2025-03-01"))
            }
        }
        return ftsAvailable
    }

    private fun validate() = RegionPackStructureValidator.validate(fixture, area, today)
    private fun update(sql: String) = SQLiteDatabase.openDatabase(fixture.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.execSQL(sql) }

    @Test fun validSyntheticSchemaIsNotEvidenceOfRealReview() {
        assumeTrue("Device SQLite does not support FTS5", fixture())
        val original = fixture.readBytes()
        assertEquals(RegionPackStructureResult.VALID, validate())
        assertArrayEquals(original, fixture.readBytes())
    }

    @Test fun absentFtsFailsClosed() {
        fixture(includeFts = false)
        assertEquals(RegionPackStructureResult.SEARCH_UNAVAILABLE, validate())
    }

    @Test fun wrongAreaAndMalformedPlacesAreRejectedBeforeSearch() {
        fixture(includeFts = false)
        assertEquals(RegionPackStructureResult.METADATA,
            RegionPackStructureValidator.validate(fixture, RegionPackArea.SHIMLA, today))
        update("UPDATE place SET lat = 999 WHERE id = 1")
        assertEquals(RegionPackStructureResult.PLACES, validate())
    }

    @Test fun missingReviewAndStaleSafetyNotesAreRejected() {
        fixture(includeFts = false)
        update("DELETE FROM checked_place WHERE place_id = 1")
        assertEquals(RegionPackStructureResult.REVIEWS, validate())
        update("INSERT INTO checked_place VALUES (1, '2025-03-01')")
        update("UPDATE safety_note SET reviewed_on = '2024-09-30' WHERE topic = 'monsoon'")
        assertEquals(RegionPackStructureResult.SAFETY_NOTES, validate())
    }

    @Test fun invalidCandidateDoesNotReplaceInstalledPack() {
        fixture(includeFts = false)
        val bytes = fixture.readBytes()
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        val installed = File(directory, area.fileName).apply { writeText("old synthetic data") }
        val result = RegionPackInstaller(directory).install(area, RegionPackCandidate(bytes.size.toLong(), hash),
            { bytes.inputStream() }, { staged, selected ->
                RegionPackStructureValidator.validate(staged, selected, today) == RegionPackStructureResult.VALID
            })
        assertEquals(RegionPackInstallResult.VALIDATION_FAILED, result)
        assertEquals("old synthetic data", installed.readText())
    }

    @Test fun corruptFileIsUnreadable() {
        fixture.writeText("not sqlite")
        assertEquals(RegionPackStructureResult.UNREADABLE, validate())
    }
}
