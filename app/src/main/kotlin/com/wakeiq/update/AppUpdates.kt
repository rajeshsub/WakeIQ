package com.wakeiq.update

import kotlinx.coroutines.flow.StateFlow

/** What the app tells about its next version. */
data class UpdateState(val phase: Phase = Phase.NOT_CHECKED, val version: String? = null) {
    enum class Phase {
        /** Nobody has looked since the app started. */
        NOT_CHECKED,
        UP_TO_DATE,
        CHECKING,
        DOWNLOADING,

        /** On the phone and checked. It waits for a quiet moment, or for Wi-Fi when not yet downloaded. */
        WAITING,
        INSTALLING,

        /** Android wants the user's own press. */
        NEEDS_PRESS,

        /** Android does not let WakeIQ install anything yet. */
        NEEDS_ALLOWING,
        FAILED,

        /** The file was not a genuine WakeIQ, so it was thrown away. */
        REFUSED,
    }

    val needsUser: Boolean get() = phase == Phase.NEEDS_PRESS || phase == Phase.NEEDS_ALLOWING
}

/**
 * How WakeIQ replaces itself with its next version. Only the "full" build can: the "foss" build has
 * no internet permission and leaves updates to the store it came from. See
 * docs/adr/0011-the-app-updates-itself.md.
 */
interface AppUpdates {
    val canUpdate: Boolean
    val state: StateFlow<UpdateState>

    /** Called at each start of the app's process, also when it runs unseen. */
    fun start()

    /** Looks for a new version now, because the user asked. Installing it stays a second press. */
    fun checkNow()

    /** Installs the new version now, on any network and in view of the user, because the user asked. */
    fun installNow()

    /** Opens the page where Android lets the user allow WakeIQ to install its updates. */
    fun askToInstall()
}

/** What the button beside the version does, which its text says too. */
fun AppUpdates.goOn() = when (state.value.phase) {
    UpdateState.Phase.NEEDS_ALLOWING -> askToInstall()
    UpdateState.Phase.WAITING, UpdateState.Phase.NEEDS_PRESS -> installNow()
    else -> checkNow()
}
