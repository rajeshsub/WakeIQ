package com.wakeiq.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** A version as WakeIQ counts them: three numbers, compared one by one. */
data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
    override fun compareTo(other: Version): Int = compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val PATTERN = Regex("""v?(\d{1,5})\.(\d{1,5})\.(\d{1,5})""")

        /** Null for anything else, a test version such as 1.2.0-beta included. */
        fun parse(text: String): Version? =
            PATTERN.matchEntire(text)?.destructured?.let { (a, b, c) -> Version(a.toInt(), b.toInt(), c.toInt()) }
    }
}

/** The release that every phone should have, with the file for this build of the app. */
data class Release(val version: Version, val url: String, val sha256: String, val size: Long)

/** Reads GitHub's answer about the latest release. */
object Releases {
    const val LATEST = "https://api.github.com/repos/rajeshsub/WakeIQ/releases/latest"
    private const val DOWNLOADS = "https://github.com/rajeshsub/WakeIQ/releases/download/"
    private const val FILE = "app-full-release.apk"

    /** WakeIQ is about 60 MB. Anything near this is not WakeIQ. */
    private const val MAX_BYTES = 200L * 1024 * 1024
    private val DIGEST = Regex("sha256:([0-9a-f]{64})")
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Answer(
        @SerialName("tag_name") val tag: String,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<Asset> = emptyList(),
    )

    @Serializable
    private data class Asset(
        val name: String,
        val size: Long,
        val digest: String? = null,
        @SerialName("browser_download_url") val url: String,
    )

    /** Null when there is nothing in it that a phone may install. */
    fun read(text: String): Release? {
        val answer = try {
            json.decodeFromString<Answer>(text)
        } catch (_: SerializationException) {
            return null
        }
        val version = Version.parse(answer.tag)
        val file = answer.assets.singleOrNull { it.name == FILE }
        val sha256 = file?.digest?.let { DIGEST.matchEntire(it)?.groupValues?.get(1) }
        if (answer.draft || answer.prerelease || version == null || file == null || sha256 == null) return null
        val isSane = file.size in 1..MAX_BYTES && file.url == "$DOWNLOADS${answer.tag}/$FILE"
        return if (isSane) Release(version, file.url, sha256, file.size) else null
    }
}
