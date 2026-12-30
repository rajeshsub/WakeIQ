package com.wakeiq.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.wakeiq.core.InstrumentedOnly

/** 0.1.0 to 0.1.1: alarms got a color. */
@InstrumentedOnly
object Migration2To3 : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE alarms ADD COLUMN colorIndex INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * 0.1.5 to 0.2.0: the settings every alarm shares leave the rows, and each alarm keeps when it last
 * rang and until when it is snoozed. When it last rang is not known, so all of them count from now:
 * an update at 7:05 must not ring the 7:00 alarm again.
 *
 * Only the nap rule ever wrote a gentle start of 0 minutes, and it wrote it to repeating alarms too,
 * along with "smart wake off". Those get smart wake back.
 */
@InstrumentedOnly
@Suppress("MagicNumber") // The two versions it goes between.
object Migration3To4 : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE alarms_new (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                hour INTEGER NOT NULL,
                minute INTEGER NOT NULL,
                daysOfWeek TEXT NOT NULL,
                isEnabled INTEGER NOT NULL,
                soundType TEXT NOT NULL,
                bundledSoundName TEXT NOT NULL,
                customUri TEXT,
                peakVolume REAL NOT NULL,
                label TEXT NOT NULL,
                useSmartWake INTEGER NOT NULL,
                colorIndex INTEGER NOT NULL,
                onceOn TEXT,
                isNap INTEGER NOT NULL,
                lastRingAt INTEGER,
                snoozedUntil INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO alarms_new
            SELECT id, hour, minute, daysOfWeek, isEnabled, soundType, bundledSoundName, customUri, peakVolume, label,
                CASE WHEN rampDurationMinutes = 0 AND daysOfWeek <> '' THEN 1 ELSE useSmartWake END,
                colorIndex, NULL,
                CASE WHEN rampDurationMinutes = 0 AND daysOfWeek = '' THEN 1 ELSE 0 END,
                CAST(strftime('%s', 'now') AS INTEGER) * 1000, NULL
            FROM alarms
            """.trimIndent(),
        )
        db.execSQL("DROP TABLE alarms")
        db.execSQL("ALTER TABLE alarms_new RENAME TO alarms")
    }
}
