package org.ghumighumi.app

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

/** Exercises Android's own SQLite and filesystem with a synthetic, unreviewed fixture. */
@RunWith(AndroidJUnit4::class)
class RegionPackInstallerDeviceTest {
    private lateinit var directory: File
    private lateinit var fixture: File
    private val area = RegionPackArea.KULLU_MANALI

    @Before fun setUp() {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        directory = createTempDir(prefix = "pack-install-", directory = cache)
        fixture = File(directory, "fixture.sqlite")
        SQLiteDatabase.openOrCreateDatabase(fixture, null).use { db ->
            db.execSQL("CREATE TABLE metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            db.execSQL("INSERT INTO metadata VALUES ('area', 'Kullu-Manali')")
        }
    }

    @After fun tearDown() { directory.deleteRecursively() }

    @Test fun syntheticStageCanBeReadBySQLiteAndReplacedAtomically() {
        val bytes = fixture.readBytes()
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        val destination = File(directory, area.fileName)
        destination.writeText("old synthetic data")
        val result = RegionPackInstaller(directory).install(area, RegionPackCandidate(bytes.size.toLong(), hash),
            { bytes.inputStream() }, { staged, expected ->
                SQLiteDatabase.openDatabase(staged.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    db.rawQuery("SELECT value FROM metadata WHERE key = ?", arrayOf("area")).use { cursor ->
                        cursor.moveToFirst() && cursor.getString(0) == expected.label
                    }
                }
            })
        assertEquals(RegionPackInstallResult.INSTALLED, result)
        assertArrayEquals(bytes, destination.readBytes())
        assertTrue(directory.listFiles()!!.none { it.name.endsWith(".stage") })
    }

    @Test fun rejectedCandidateDoesNotReplaceExistingPack() {
        val bytes = fixture.readBytes()
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        val destination = File(directory, area.fileName)
        destination.writeText("old synthetic data")
        val result = RegionPackInstaller(directory).install(area, RegionPackCandidate(bytes.size.toLong(), hash),
            { bytes.inputStream() }, { _, _ -> false })
        assertEquals(RegionPackInstallResult.VALIDATION_FAILED, result)
        assertEquals("old synthetic data", destination.readText())
        assertTrue(directory.listFiles()!!.none { it.name.endsWith(".stage") })
    }
}
