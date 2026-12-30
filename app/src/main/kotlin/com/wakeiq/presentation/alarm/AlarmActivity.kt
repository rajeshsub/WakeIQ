package com.wakeiq.presentation.alarm

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.presentation.theme.WakeIQTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * The ringing screen, shown over the lock. It never asks for the phone to be unlocked: a PIN pad
 * would lie over the two buttons someone half asleep is looking for.
 */
@AndroidEntryPoint
@InstrumentedOnly
class AlarmActivity : ComponentActivity() {

    private val viewModel: AlarmViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(dark, dark)
        showOverLock()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                viewModel.state.collect { if (it == null) finish() else light(it) }
            }
        }
        setContent {
            WakeIQTheme {
                val state = viewModel.state.collectAsStateWithLifecycle().value ?: return@WakeIQTheme
                RingScreen(
                    state = state,
                    actions = RingActions(
                        snooze = viewModel::snooze,
                        stop = viewModel::stop,
                        stopSnooze = viewModel::stopSnooze,
                        ringAgainLater = viewModel::ringAgainLater,
                        done = viewModel::close,
                    ),
                )
            }
        }
    }

    // Snoozed or stopped and put down: the lock screen comes back by itself.
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && viewModel.state.value !is RingScreenState.Ringing) viewModel.close()
    }

    private fun showOverLock() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
    }

    // The screen brightens with the sound, and stays on only while it rings.
    private fun light(state: RingScreenState) {
        val ringing = state as? RingScreenState.Ringing
        if (ringing != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        window.attributes = window.attributes.apply {
            screenBrightness =
                ringing?.progress?.coerceAtLeast(DIMMEST) ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }

    companion object {
        // Zero can turn the screen off altogether on some phones.
        private const val DIMMEST = 0.01f

        fun intent(context: Context): Intent = Intent(context, AlarmActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
