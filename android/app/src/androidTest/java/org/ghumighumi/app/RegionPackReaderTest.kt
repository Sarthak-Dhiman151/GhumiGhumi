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

/** Synthetic data only. This is a compatibility test, never a reviewed travel pack. */
@RunWith(AndroidJUnit4::class)
class RegionPackReaderTest {
    private lateinit var file: File

    @Before fun setUp() {
        file = File.createTempFile("region-test-", ".sqlite", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
    }

    @After fun tearDown() {
        file.delete()
        File(file.path + "-journal").delete()
        File(file.path + "-wal").delete()
        File(file.path + "-shm").delete()
    }

    private fun fixture(withFts: Boolean = true): Boolean {
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            db.execSQL("INSERT INTO metadata VALUES ('area', 'Kullu-Manali'), ('source_format', 'json-array-v1')")
            db.execSQL("""CREATE TABLE place (id INTEGER PRIMARY KEY, name TEXT, name_hi TEXT, category TEXT,
                lat REAL, lon REAL, district TEXT, summary TEXT, source TEXT, updated_at TEXT)""")
            if (!withFts) return false
            try {
                db.execSQL("CREATE VIRTUAL TABLE place_fts USING fts5(name, name_hi, summary, tips, content='place', content_rowid='id')")
            } catch (_: SQLiteException) {
                return false // Some Android SQLite builds have no FTS5; don't misreport support.
            }
            for (id in 1..7) {
                db.execSQL("INSERT INTO place VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    arrayOf(id, "Synthetic Orchard $id", "नमूना", "test", 1.0, 2.0, "Kullu-Manali", null, "[]", "2025-01-01"))
                db.execSQL("INSERT INTO place_fts(rowid, name, name_hi, summary, tips) VALUES (?, ?, ?, ?, ?)",
                    arrayOf(id, "Synthetic Orchard $id", "नमूना", null, null))
            }
        }
        return true
    }

    @Test fun missingFtsFailsClosedInsteadOfCrashing() {
        fixture(withFts = false)
        assertEquals(RegionPackSearchResult.Unavailable, RegionPackReader.search(file, "Kullu-Manali", "synthetic"))
    }

    @Test fun searchReturnsAtMostFiveAndPreservesUntrustedFields() {
        assumeTrue("Device SQLite does not support FTS5", fixture())
        val original = file.readBytes()
        val result = RegionPackReader.search(file, "Kullu-Manali", "synthetic orchard")
        assertArrayEquals(original, file.readBytes())
        assertTrue(result is RegionPackSearchResult.Matches)
        val places = (result as RegionPackSearchResult.Matches).places
        assertEquals(5, places.size)
        assertTrue(places.all { it.name.startsWith("Synthetic Orchard") && it.sourceJson == "[]" })
        assertEquals(RegionPackSearchResult.Matches(emptyList()), RegionPackReader.search(file, "Kullu-Manali", "nonexistent"))
    }

    @Test fun ftsOperatorsAreNotExecutableAndWrongAreaFailsClosed() {
        assumeTrue("Device SQLite does not support FTS5", fixture())
        assertEquals(RegionPackSearchResult.Matches(emptyList()), RegionPackReader.search(file, "Kullu-Manali", "synthetic OR nonexistent"))
        assertEquals(RegionPackSearchResult.Unavailable, RegionPackReader.search(file, "Shimla", "synthetic"))
        assertEquals(RegionPackSearchResult.InvalidQuery, RegionPackReader.search(file, "Kullu-Manali", "*"))
    }

    @Test fun invalidCoordinatesFailClosed() {
        assumeTrue("Device SQLite does not support FTS5", fixture())
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("UPDATE place SET lat = 999 WHERE id = 1")
        }
        assertEquals(RegionPackSearchResult.Unavailable, RegionPackReader.search(file, "Kullu-Manali", "synthetic"))
    }

    @Test fun missingOrCorruptDatabaseFailsClosed() {
        file.writeText("not a sqlite database")
        assertEquals(RegionPackSearchResult.Unavailable, RegionPackReader.search(file, "Kullu-Manali", "synthetic"))
        file.delete()
        assertEquals(RegionPackSearchResult.Unavailable, RegionPackReader.search(file, "Kullu-Manali", "synthetic"))
    }
}
