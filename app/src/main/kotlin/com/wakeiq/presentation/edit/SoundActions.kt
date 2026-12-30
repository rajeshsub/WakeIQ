package com.wakeiq.presentation.edit

import android.net.Uri
import com.wakeiq.domain.model.BundledSound

class SoundActions(
    val back: () -> Unit = {},
    val pick: (BundledSound) -> Unit = {},
    val playOwn: () -> Unit = {},
    val addOwn: (Uri) -> Unit = {},
    val stop: () -> Unit = {},
)
