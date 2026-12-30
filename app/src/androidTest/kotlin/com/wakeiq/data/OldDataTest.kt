package com.wakeiq.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wakeiq.data.db.AlarmDatabase
import com.wakeiq.data.db.Migration2To3
import com.wakeiq.data.db.Migration3To4
import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.BundledSound
import com.wakeiq.domain.model.SoundConfig
import com.wakeiq.domain.model.SoundType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant

/**
 * Alarms made in an older version, opened by this one. Room compares the table with what the code
 * expects when it opens the file, so a wrong migration fails here and not on somebody's phone.
 */
@RunWith(AndroidJUnit4::class)
class OldDataTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    @After
    fun clean() {
        context.deleteDatabase(NAME)
    }

    private fun oldDatabase(version: Int, vararg rows: String) {
        val color = if (version >= 3) ", colorIndex INTEGER NOT NULL" else ""
        context.openOrCreateDatabase(NAME, Context.MODE_PRIVATE, null).use { db: SQLiteDatabase ->
            db.execSQL(
                "CREATE TABLE alarms (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, hour INTEGER NOT NULL, " +
                    "minute INTEGER NOT NULL, daysOfWeek TEXT NOT NULL, isEnabled INTEGER NOT NULL, " +
                    "soundType TEXT NOT NULL, bundledSoundName TEXT NOT NULL, customUri TEXT, " +
                    "peakVolume REAL NOT NULL, smartWindowMinutes INTEGER NOT NULL, " +
                    "rampDurationMinutes INTEGER NOT NULL, motionSensitivity TEXT NOT NULL, " +
                    "snoozeMinutes INTEGER NOT NULL, label TEXT NOT NULL, useSmartWake INTEGER NOT NULL$color)",
            )
            rows.forEach { db.execSQL("INSERT INTO alarms VALUES ($it)") }
            db.version = version
        }
    }

    private fun opened(): List<Alarm> {
        val database = Room.databaseBuilder(context, AlarmDatabase::class.java, NAME)
            .addMigrations(Migration2To3, Migration3To4)
            .build()
        return runBlocking { database.alarmDao().observeAll().first() }.map { it.toDomain() }
            .also { database.close() }
    }

    @Test
    fun alarmsFromTheLastVersionAreAllThere() {
        oldDatabase(
            version = 3,
            "4, 6, 0, 'MONDAY,FRIDAY', 1, 'BUNDLED', 'PIANO', NULL, 0.5, 30, 5, 'HIGH', 9, 'Work', 1, 3",
            "7, 8, 30, '', 0, 'CUSTOM', 'STREAM', 'content://media/7', 0.8, 0, 0, 'LOW', 5, '', 0, 0",
        )

        val piano = SoundConfig(SoundType.BUNDLED, BundledSound.PIANO, peakVolume = 0.5f)
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)
        val work = Alarm(4, 6, 0, days, true, piano, "Work", useSmartWake = true, colorIndex = 3)
        val own = SoundConfig(SoundType.CUSTOM, BundledSound.STREAM, "content://media/7", 0.8f)
        val nap = Alarm(7, 8, 30, emptySet(), false, own, "", useSmartWake = false, colorIndex = 0, isNap = true)
        val alarms = opened()
        assertEquals(listOf(work, nap), alarms.map { it.copy(lastRingAt = null) })
        // They count from the update, so it does not ring again for a time that has just passed.
        assertTrue(alarms.all { Duration.between(it.lastRingAt, Instant.now()) < Duration.ofMinutes(5) })
    }

    // The old nap rule switched the gentle start and smart wake off for good, for repeating alarms too.
    @Test
    fun aRepeatingAlarmThatWasTakenForANapStartsGentlyAgain() {
        oldDatabase(version = 3, "1, 6, 0, 'MONDAY', 1, 'BUNDLED', 'PIANO', NULL, 0.8, 30, 0, 'MEDIUM', 9, '', 0, 0")

        val alarm = opened().single()
        assertEquals(false, alarm.isNap)
        assertEquals(true, alarm.useSmartWake)
    }

    @Test
    fun alarmsFromTheFirstVersionGetNoColor() {
        oldDatabase(
            version = 2,
            "1, 7, 0, 'SUNDAY', 1, 'BUNDLED', 'BIRDS_LIGHT_RAIN', NULL, 0.8, 30, 5, 'MEDIUM', 9, '', 1",
        )

        assertEquals(
            Alarm(id = 1, hour = 7, minute = 0, daysOfWeek = setOf(DayOfWeek.SUNDAY)),
            opened().single().copy(lastRingAt = null),
        )
    }

    private companion object {
        const val NAME = "old_data_test"
    }
}
