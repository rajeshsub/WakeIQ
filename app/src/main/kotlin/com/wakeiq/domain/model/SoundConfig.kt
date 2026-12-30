package com.wakeiq.domain.model

data class SoundConfig(
    val type: SoundType = SoundType.BUNDLED,
    val bundledSound: BundledSound = BundledSound.BIRDS_LIGHT_RAIN,
    /** Address of the user's own sound: the app's copy, or the original when it could not be copied. */
    val customUri: String? = null,
    val peakVolume: Float = 0.8f,
)

enum class SoundType { BUNDLED, CUSTOM }
