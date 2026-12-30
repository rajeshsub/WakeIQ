package com.wakeiq.update

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class ReleasesTest {
    private val hash = "ab".repeat(32)
    private val page = "https://github.com/rajeshsub/WakeIQ/releases/download"

    private fun answer(
        tag: String = "v0.2.1",
        flags: String = "",
        size: Long = 60_000_000,
        digest: String? = "sha256:$hash",
        url: String = "$page/v0.2.1/app-full-release.apk",
        name: String = "app-full-release.apk",
    ) = """
        {"tag_name": "$tag", "name": "WakeIQ", "body": "Fixes", $flags "assets": [
          {"name": "app-foss-release.apk", "size": 5, "digest": "sha256:$hash", "browser_download_url": "$page/x"},
          {"name": "$name", "size": $size, "digest": ${digest?.let { "\"$it\"" }}, "browser_download_url": "$url"}
        ]}
    """

    @Test
    fun `the file for this build is found among the others`() {
        val expected = Release(Version(0, 2, 1), "$page/v0.2.1/app-full-release.apk", hash, 60_000_000)
        assertEquals(expected, Releases.read(answer()))
    }

    @Test
    fun `nothing unfinished is offered`() {
        assertNull(Releases.read(answer(flags = "\"draft\": true,")))
        assertNull(Releases.read(answer(flags = "\"prerelease\": true,")))
        assertNull(Releases.read(answer(tag = "v0.2.1-beta")))
    }

    @Test
    fun `a file without a checksum, of a wild size or from elsewhere is not offered`() {
        assertNull(Releases.read(answer(digest = null)))
        assertNull(Releases.read(answer(digest = "md5:$hash")))
        assertNull(Releases.read(answer(size = 0)))
        assertNull(Releases.read(answer(size = 300L * 1024 * 1024)))
        assertNull(Releases.read(answer(url = "https://github.com.example.org/app-full-release.apk")))
        assertNull(Releases.read(answer(url = "$page/v0.1.0/app-full-release.apk")))
        assertNull(Releases.read(answer(name = "app.apk")))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "not json", "{}", "[]", "{\"message\": \"rate limit\"}", "{\"tag_name\": 7}"])
    fun `an answer that makes no sense is no release`(text: String) {
        assertNull(Releases.read(text))
    }

    @Test
    fun `versions are numbers and not text`() {
        assertTrue(Version.parse("0.10.0")!! > Version.parse("v0.9.9")!!)
        assertTrue(Version.parse("1.0.0")!! > Version.parse("0.99.99")!!)
        assertEquals("0.2.1", Version.parse("v0.2.1").toString())
        listOf("0.2", "0.2.1.4", "0.2.1-rc1", "123456.0.0", "v").forEach { assertNull(Version.parse(it), it) }
    }
}
