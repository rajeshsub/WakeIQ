package com.wakeiq.update

import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.UserManager
import android.provider.Settings
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.wakeiq.BuildConfig
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.data.preferences.AppPreferences
import com.wakeiq.domain.alarm.AlarmRinger
import com.wakeiq.domain.alarm.ComingRing
import com.wakeiq.domain.alarm.TimeSource
import com.wakeiq.domain.repository.AlarmRepository
import com.wakeiq.update.UpdateState.Phase
import dagger.Binds
import dagger.Lazy
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** What the user wants from a pass, if anything. */
enum class Asked { NOT, TO_CHECK, TO_INSTALL }

/** Everything an install must not disturb. */
@InstrumentedOnly
class AlarmCalm @Inject constructor(
    private val repository: AlarmRepository,
    private val ringer: AlarmRinger,
    private val prefs: AppPreferences,
    private val time: TimeSource,
) {
    suspend fun moment(isOnScreen: Boolean, away: Duration?): UpdateRules.Moment {
        val now = time.now()
        return UpdateRules.Moment(
            now = now,
            isIdle = ringer.state.value.isIdle,
            coming = ComingRing.first(repository.getAll(), prefs.ringSettings.first(), now),
            isOnScreen = isOnScreen,
            away = away,
        )
    }
}

/** The tools of one update, each with a single job. */
@InstrumentedOnly
class UpdateTools @Inject constructor(
    val source: ReleaseSource,
    val inspector: ApkInspector,
    val installer: Installer,
    val calm: AlarmCalm,
    val notifications: UpdateNotifications,
)

/**
 * Keeps this build up to date from the project's own releases on GitHub: looks once a day and when
 * the app opens, downloads on Wi-Fi, checks the file, and installs it when no alarm is near and
 * nobody is looking. The decisions are in [UpdateRules] and [Releases].
 */
@Singleton
@InstrumentedOnly
@Suppress("TooManyFunctions")
class GitHubUpdates @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferences,
    private val tools: Lazy<UpdateTools>,
) : AppUpdates {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val oneAtATime = Mutex()
    private val memory by lazy { context.getSharedPreferences("updates", Context.MODE_PRIVATE) }
    private val _state = MutableStateFlow(UpdateState())
    private var screens = 0
    private var leftAt: Long? = null

    override val canUpdate = true
    override val state: StateFlow<UpdateState> = _state.asStateFlow()
    val isOnScreen: Boolean get() = screens > 0

    override fun start() {
        (context as Application).registerActivityLifecycleCallbacks(ScreenCounter())
        // Before the first unlock after a restart there is nothing to update with.
        if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return
        remembered()?.let { _state.value = it }
        val daily = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS).setConstraints(online()).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("updates", ExistingPeriodicWorkPolicy.KEEP, daily)
    }

    override fun checkNow() {
        scope.launch { run(Asked.TO_CHECK) }
    }

    override fun installNow() {
        scope.launch { run(Asked.TO_INSTALL) }
    }

    override fun askToInstall() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val page = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        try {
            context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Timber.w(e, "This phone has no such page")
        }
    }

    fun show(phase: Phase, version: String?) {
        _state.value = UpdateState(phase, version)
        memory.edit {
            if (_state.value.needsUser) putString(WAITING, "$phase $version") else remove(WAITING)
        }
    }

    /** One pass: look, download, check, install. Ends early wherever something has to wait. */
    @Suppress("TooGenericExceptionCaught")
    suspend fun run(asked: Asked = Asked.NOT) = oneAtATime.withLock {
        if (asked == Asked.NOT && !prefs.updatesByThemselves.first()) return@withLock
        val before = _state.value
        try {
            withContext(Dispatchers.IO) { pass(asked) }
        } catch (e: CancellationException) {
            show(before.phase, before.version)
            throw e
        } catch (e: Exception) {
            // The network, a full phone, or an installer that some maker changed. It is tried again.
            Timber.w(e, "The update has to wait")
            if (asked == Asked.NOT) show(before.phase, before.version) else show(Phase.FAILED, before.version)
        }
    }

    private suspend fun pass(asked: Asked) {
        if (asked != Asked.NOT) show(Phase.CHECKING, _state.value.version)
        val release = tools.get().source.latest() ?: throw IOException("GitHub's answer has no release for this phone")
        val current = checkNotNull(Version.parse(BuildConfig.VERSION_NAME))
        if (release.version <= current) {
            folder().deleteRecursively()
            tools.get().notifications.clear()
            show(Phase.UP_TO_DATE, null)
            return
        }
        val version = release.version.toString()
        // A file that was refused stays refused. It is not downloaded again each day.
        if (asked == Asked.NOT && memory.getString(REFUSED, null) == release.sha256) {
            show(Phase.REFUSED, version)
            return
        }
        val file = fetched(release, asked)
        when {
            file == null -> show(Phase.WAITING, version)
            isGenuine(release, file) -> install(release, file, asked == Asked.TO_INSTALL)
            else -> show(Phase.REFUSED, version)
        }
    }

    private fun fetched(release: Release, asked: Asked): File? {
        val file = File(folder(), "${release.sha256}.apk")
        folder().listFiles().orEmpty().filter { it != file }.forEach { it.delete() }
        if (file.length() == release.size) return file
        // 60 MB is Wi-Fi's business, unless the user wants it now.
        val isMetered = context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered
        if (isMetered && asked != Asked.TO_INSTALL) return null
        show(Phase.DOWNLOADING, release.version.toString())
        folder().mkdirs()
        tools.get().source.download(release, file)
        return file
    }

    private fun isGenuine(release: Release, file: File): Boolean {
        val inspector = tools.get().inspector
        val refusal = UpdateRules.refusal(release, inspector.of(file), inspector.installed()) ?: return true
        Timber.e("Threw away version ${release.version}: $refusal")
        memory.edit { putString(REFUSED, release.sha256) }
        file.delete()
        return false
    }

    private suspend fun install(release: Release, file: File, isAsked: Boolean) {
        val version = release.version.toString()
        val away = leftAt?.let { Duration.ofMillis(SystemClock.elapsedRealtime() - it) }
        when {
            !tools.get().installer.mayInstall() -> {
                show(Phase.NEEDS_ALLOWING, version)
                if (!isOnScreen) tools.get().notifications.askForPress(version)
            }
            !isAsked && isWaitingForPress(version) -> show(Phase.NEEDS_PRESS, version)
            !UpdateRules.mayInstall(tools.get().calm.moment(isOnScreen, away), isAsked) -> show(Phase.WAITING, version)
            else -> {
                show(Phase.INSTALLING, version)
                tools.get().installer.install(release, file)
            }
        }
    }

    private fun isWaitingForPress(version: String) = memory.getString(WAITING, null) == "${Phase.NEEDS_PRESS} $version"

    private fun remembered(): UpdateState? {
        val (phase, version) = memory.getString(WAITING, null)?.split(" ")?.takeIf { it.size == 2 } ?: return null
        return Phase.entries.find { it.name == phase }?.let { UpdateState(it, version) }
            ?.takeIf { version != BuildConfig.VERSION_NAME }
    }

    private fun folder() = File(context.filesDir, "updates")

    private fun online() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    private fun runSoon(after: Duration) {
        val work = OneTimeWorkRequestBuilder<UpdateWorker>()
            .setConstraints(online())
            .setInitialDelay(after.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        // In the first moment after an unlock the planner may not be there yet, and the ringing screen
        // may be up. The daily look comes anyway.
        runCatching {
            WorkManager.getInstance(context).enqueueUniqueWork("update_soon", ExistingWorkPolicy.REPLACE, work)
        }
            .onFailure { Timber.w(it, "Could not plan an update") }
    }

    @InstrumentedOnly
    private inner class ScreenCounter : Application.ActivityLifecycleCallbacks {
        // The ringing screen can be up before the first unlock, when no work can be planned.
        private fun canPlan() = context.getSystemService(UserManager::class.java).isUserUnlocked

        override fun onActivityStarted(activity: Activity) {
            if (screens++ == 0 && canPlan()) runSoon(Duration.ZERO)
        }

        override fun onActivityStopped(activity: Activity) {
            if (--screens > 0) return
            leftAt = SystemClock.elapsedRealtime()
            if (canPlan() && _state.value.phase == Phase.WAITING) runSoon(UpdateRules.AWAY)
        }

        override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit

        override fun onActivityResumed(activity: Activity) = Unit

        override fun onActivityPaused(activity: Activity) = Unit

        override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit

        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private companion object {
        const val WAITING = "waiting"
        const val REFUSED = "refused"
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class UpdatesModule {
    @Binds
    abstract fun bindUpdates(impl: GitHubUpdates): AppUpdates
}
