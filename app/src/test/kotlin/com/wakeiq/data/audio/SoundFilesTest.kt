package com.wakeiq.data.audio

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.io.ByteArrayOutputStream
import java.io.IOException

class SoundFilesTest {
    @ParameterizedTest
    @CsvSource(
        "morning raga.mp3, morning raga.mp3",
        "../../databases/alarms.db, _.._databases_alarms.db",
        "a/b\\c.ogg, a_b_c.ogg",
        "'  .hidden ', hidden",
        ".., sound",
        "'', sound",
    )
    fun `a name from another app cannot point out of its folder`(given: String, expected: String) {
        assertEquals(expected, SoundFiles.safeName(given))
    }

    @Test
    fun `control characters go, and a long name keeps its end`() {
        assertEquals("a_b.mp3", SoundFiles.safeName("a\nb.mp3"))
        val long = SoundFiles.safeName("x".repeat(500) + ".mp3")
        assertEquals(100, long.length)
        assertEquals("mp3", long.substringAfterLast('.'))
    }

    @Test
    fun `a file is copied whole`() {
        val bytes = ByteArray(20_000) { it.toByte() }
        val copy = ByteArrayOutputStream()
        SoundFiles.copy(bytes.inputStream(), copy, maxBytes = 20_000)
        assertArrayEquals(bytes, copy.toByteArray())
    }

    @Test
    fun `an empty file and one that never ends are refused`() {
        assertThrows(IOException::class.java) {
            SoundFiles.copy(ByteArray(0).inputStream(), ByteArrayOutputStream())
        }
        assertThrows(IOException::class.java) {
            SoundFiles.copy(ByteArray(20_001).inputStream(), ByteArrayOutputStream(), maxBytes = 20_000)
        }
    }
}
