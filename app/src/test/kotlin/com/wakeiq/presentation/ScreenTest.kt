package com.wakeiq.presentation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import com.wakeiq.data.phone.PhonePermission
import com.wakeiq.data.phone.PhonePermissions
import com.wakeiq.data.preferences.AppPreferences
import com.wakeiq.domain.alarm.SimulatedPhone
import com.wakeiq.update.AppUpdates
import com.wakeiq.update.UpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach

/** What a screen's view model stands on: a simulated phone at 10 PM on Monday, June 1, 2026. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class ScreenTest {
    protected val prefs = AppPreferences(MemoryStore())
    protected val phone = SimulatedPhone("2026-06-01T22:00:00", settingsFrom = prefs)
    protected val permissions = FakePermissions()
    protected val updates = FakeUpdates()
    private val main = UnconfinedTestDispatcher()
    private val models = ViewModelStore()

    @BeforeEach
    fun setMain() = Dispatchers.setMain(main)

    @AfterEach
    fun resetMain() = Dispatchers.resetMain()

    /** Ends [this] with the test, as Android ends it with its screen. */
    protected fun <T : ViewModel> T.kept(): T = also { models.put("${models.keys().size}", it) }

    /** Runs [body] with someone looking at [screen], as Compose does. */
    protected fun showing(screen: () -> Flow<*>, body: suspend TestScope.() -> Unit) = runTest(main) {
        keepLooking(screen())
        try {
            body()
        } finally {
            models.clear()
        }
    }

    protected fun TestScope.keepLooking(screen: Flow<*>) {
        backgroundScope.launch { screen.collect {} }
    }
}

class MemoryStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}

class FakePermissions : PhonePermissions {
    var missing: List<PhonePermission> = emptyList()
    val asked = mutableListOf<PhonePermission>()

    override fun missing(): List<PhonePermission> = missing

    override fun ask(permission: PhonePermission) {
        asked += permission
    }
}

class FakeUpdates(override val canUpdate: Boolean = true) : AppUpdates {
    override val state = MutableStateFlow(UpdateState())
    var pressed = ""
        private set

    override fun start() = Unit

    override fun checkNow() {
        pressed = "check"
    }

    override fun installNow() {
        pressed = "install"
    }

    override fun askToInstall() {
        pressed = "allow"
    }
}

val <T> StateFlow<T?>.now: T get() = checkNotNull(value)
