package com.wakeiq.update

import com.wakeiq.domain.alarm.ComingRing
import java.time.Duration
import java.time.ZonedDateTime

/** What a downloaded file and the installed app say about themselves. */
data class ApkFacts(
    val packageName: String?,
    val versionName: String?,
    val versionCode: Long,
    val signers: Set<String>,
    val sha256: String,
    val size: Long,
)

enum class Refusal { UNREADABLE, WRONG_SIZE, WRONG_CHECKSUM, WRONG_APP, WRONG_SIGNER, WRONG_VERSION, NOT_NEWER }

/** Every decision about updates, as plain functions, so each one has a unit test. */
object UpdateRules {
    /** Leaving for a moment, to look something up, must not end the app behind the user's back. */
    val AWAY: Duration = Duration.ofMinutes(15)

    /** No install by itself so close to a ring. The new version sets all alarms again in seconds. */
    val CLEAR_OF_ALARM: Duration = Duration.ofHours(2)
    val CLEAR_OF_ALARM_WHEN_ASKED: Duration = Duration.ofMinutes(10)

    /**
     * Null when the file may replace the installed app. The checksum shows that it is the file GitHub
     * lists, and the signer that it was built with WakeIQ's own key, which GitHub's page cannot fake.
     */
    fun refusal(release: Release, file: ApkFacts?, installed: ApkFacts): Refusal? = when {
        file == null -> Refusal.UNREADABLE
        file.size != release.size -> Refusal.WRONG_SIZE
        file.sha256 != release.sha256 -> Refusal.WRONG_CHECKSUM
        file.packageName != installed.packageName -> Refusal.WRONG_APP
        installed.signers.isEmpty() || file.signers != installed.signers -> Refusal.WRONG_SIGNER
        file.versionName?.let(Version::parse) != release.version -> Refusal.WRONG_VERSION
        file.versionCode <= installed.versionCode -> Refusal.NOT_NEWER
        else -> null
    }

    /** The app in the moment an install could start. */
    data class Moment(
        val now: ZonedDateTime,
        /** Nothing rings and nothing is watched. */
        val isIdle: Boolean,
        val coming: ComingRing?,
        val isOnScreen: Boolean,
        /** Since the app was last seen, or null when it was not seen since its process began. */
        val away: Duration?,
    )

    fun mayInstall(moment: Moment, isAsked: Boolean): Boolean {
        val clear = if (isAsked) CLEAR_OF_ALARM_WHEN_ASKED else CLEAR_OF_ALARM
        val firstSound = moment.coming?.let(::firstSoundOf)
        val isClear = firstSound == null || Duration.between(moment.now, firstSound) > clear
        val isUnseen = !moment.isOnScreen && (moment.away == null || moment.away >= AWAY)
        return moment.isIdle && isClear && moment.coming !is ComingRing.AfterSnooze && (isAsked || isUnseen)
    }

    private fun firstSoundOf(ring: ComingRing): ZonedDateTime =
        (ring as? ComingRing.Gentle)?.let { it.watchFrom ?: it.quietFrom } ?: ring.at
}
