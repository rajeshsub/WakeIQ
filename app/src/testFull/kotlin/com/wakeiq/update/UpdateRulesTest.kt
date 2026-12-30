package com.wakeiq.update

import com.wakeiq.domain.alarm.ComingRing
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.ZonedDateTime

class UpdateRulesTest {
    @Nested
    inner class `A downloaded file` {
        private val release = Release(Version(0, 2, 1), "https://example.org", "aa", 100)
        private val installed = ApkFacts("com.wakeiq", "0.2.0", 4, setOf("key"), "", 0)
        private val good = ApkFacts("com.wakeiq", "0.2.1", 5, setOf("key"), "aa", 100)

        private fun refusal(file: ApkFacts?) = UpdateRules.refusal(release, file, installed)

        @Test
        fun `that is a newer WakeIQ from the same maker may be installed`() {
            assertNull(refusal(good))
        }

        @Test
        fun `is refused for anything that does not fit`() {
            assertEquals(Refusal.UNREADABLE, refusal(null))
            assertEquals(Refusal.WRONG_SIZE, refusal(good.copy(size = 99)))
            assertEquals(Refusal.WRONG_CHECKSUM, refusal(good.copy(sha256 = "ab")))
            assertEquals(Refusal.WRONG_APP, refusal(good.copy(packageName = "org.example")))
            assertEquals(Refusal.WRONG_SIGNER, refusal(good.copy(signers = setOf("other"))))
            assertEquals(Refusal.WRONG_SIGNER, refusal(good.copy(signers = setOf("key", "other"))))
            assertEquals(Refusal.WRONG_VERSION, refusal(good.copy(versionName = "0.3.0")))
            assertEquals(Refusal.WRONG_VERSION, refusal(good.copy(versionName = null)))
            assertEquals(Refusal.NOT_NEWER, refusal(good.copy(versionCode = 4)))
        }

        @Test
        fun `is refused when the installed app shows no signer to compare with`() {
            val unsigned = installed.copy(signers = emptySet())
            assertEquals(Refusal.WRONG_SIGNER, UpdateRules.refusal(release, good.copy(signers = emptySet()), unsigned))
        }
    }

    @Nested
    inner class `The moment to install` {
        private val now = ZonedDateTime.parse("2026-06-02T03:00:00+10:00[Australia/Melbourne]")
        private val quiet = UpdateRules.Moment(now, isIdle = true, coming = null, isOnScreen = false, away = null)

        private fun ringIn(hours: Long, watchBefore: Long = 30) = now.plusHours(hours).let {
            ComingRing.Gentle(it, quietFrom = it.minusMinutes(5), watchFrom = it.minusMinutes(watchBefore))
        }

        private fun byItself(moment: UpdateRules.Moment) = UpdateRules.mayInstall(moment, isAsked = false)

        private fun asked(moment: UpdateRules.Moment) = UpdateRules.mayInstall(moment, isAsked = true)

        @Test
        fun `is when nothing is near and nobody looks`() {
            assertTrue(byItself(quiet))
            assertTrue(byItself(quiet.copy(coming = ringIn(3))))
        }

        @Test
        fun `is never within two hours of the first sound`() {
            assertFalse(byItself(quiet.copy(coming = ringIn(2))))
            assertFalse(
                byItself(quiet.copy(coming = ComingRing.Gentle(now.plusMinutes(150), null, now.plusMinutes(120)))),
            )
            assertTrue(
                byItself(quiet.copy(coming = ComingRing.Gentle(now.plusMinutes(151), null, now.plusMinutes(121)))),
            )
            assertFalse(byItself(quiet.copy(coming = ComingRing.AtOnce(now.plusMinutes(119)))))
        }

        @Test
        fun `is never while something rings, is watched or is snoozed, asked or not`() {
            val snoozed = quiet.copy(coming = ComingRing.AfterSnooze(now.plusHours(5)))
            listOf(quiet.copy(isIdle = false), snoozed).forEach {
                assertFalse(byItself(it))
                assertFalse(asked(it))
            }
        }

        @Test
        fun `is not while the app is open or was left a moment ago`() {
            assertFalse(byItself(quiet.copy(isOnScreen = true)))
            assertFalse(byItself(quiet.copy(away = Duration.ofMinutes(14))))
            assertTrue(byItself(quiet.copy(away = Duration.ofMinutes(15))))
        }

        @Test
        fun `is now when the user asks, ten minutes clear of the first sound`() {
            assertTrue(asked(quiet.copy(isOnScreen = true, coming = ringIn(1))))
            assertFalse(asked(quiet.copy(isOnScreen = true, coming = ringIn(1, watchBefore = 50))))
        }
    }
}
