package com.wakeiq

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.wakeiq.data.storage.ProtectedStorage
import com.wakeiq.domain.alarm.AlarmRinger
import com.wakeiq.presentation.AppStateViewModel
import com.wakeiq.presentation.alarm.AlarmActivity
import com.wakeiq.presentation.navigation.AlarmNavGraph
import com.wakeiq.presentation.theme.WakeIQTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

private val WarmScreenTint = Color(0x26FF8F00)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var ringer: AlarmRinger

    @Inject lateinit var storage: ProtectedStorage

    private val appState: AppStateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        ignoreOutsideDirections(intent)
        super.onCreate(savedInstanceState)
        // The first start after an update can meet data that is still where 0.1 kept it.
        storage.prepare()
        enableEdgeToEdge()
        setContent {
            WakeIQTheme {
                val isScreenWarm by appState.isScreenWarm.collectAsStateWithLifecycle()
                Box(modifier = Modifier.fillMaxSize()) {
                    AlarmNavGraph()
                    if (isScreenWarm) {
                        Box(modifier = Modifier.fillMaxSize().background(WarmScreenTint))
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        ignoreOutsideDirections(intent)
        super.onNewIntent(intent)
    }

    // Whoever opens the app while it rings is looking for the way to stop it.
    override fun onStart() {
        super.onStart()
        lifecycleScope.launch {
            if (ringer.state.value.ring != null) startActivity(AlarmActivity.intent(this@MainActivity))
        }
    }

    // Any app may open this one. The navigation library reads the screen to show from the intent,
    // so what another app put in there is dropped.
    private fun ignoreOutsideDirections(intent: Intent) {
        intent.data = null
        intent.replaceExtras(null as Bundle?)
    }
}
