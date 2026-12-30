package com.wakeiq.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wakeiq.presentation.home.AlarmsScreen
import com.wakeiq.presentation.permissions.PermissionsRoute
import com.wakeiq.presentation.permissions.PermissionsViewModel
import com.wakeiq.presentation.settings.AboutScreen
import com.wakeiq.presentation.settings.PrivacyPolicyScreen
import com.wakeiq.presentation.settings.SettingsActions
import com.wakeiq.presentation.settings.SettingsScreen
import com.wakeiq.presentation.settings.SettingsViewModel

private object Routes {
    const val ALARMS = "alarms"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val PRIVACY = "privacy"
    const val PERMISSIONS = "permissions?${PermissionsViewModel.ALARM_ID}={${PermissionsViewModel.ALARM_ID}}"

    fun permissionsFor(alarmId: Long) = "permissions?${PermissionsViewModel.ALARM_ID}=$alarmId"
}

@Composable
fun AlarmNavGraph() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Routes.ALARMS) {
        composable(Routes.ALARMS) {
            AlarmsScreen(
                onOpenSettings = { nav.open(Routes.SETTINGS) },
                onNeedsAllowing = { nav.open(Routes.permissionsFor(it)) },
            )
        }
        composable(
            route = Routes.PERMISSIONS,
            arguments = listOf(
                navArgument(PermissionsViewModel.ALARM_ID) {
                    type = NavType.LongType
                    defaultValue = PermissionsViewModel.NO_ALARM
                },
            ),
        ) { PermissionsRoute(onDone = nav::back) }
        composable(Routes.SETTINGS) { SettingsRoute(nav) }
        composable(Routes.ABOUT) { AboutScreen(onBack = nav::back) }
        composable(Routes.PRIVACY) {
            val settings by hiltViewModel<SettingsViewModel>().uiState.collectAsStateWithLifecycle()
            PrivacyPolicyScreen(updatesItself = settings.update != null, onBack = nav::back)
        }
    }
}

@Composable
private fun SettingsRoute(nav: NavController, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.look() }
    SettingsScreen(
        state = state,
        actions = SettingsActions(
            back = nav::back,
            setGentleStart = viewModel::setGentleStart,
            setSmartWake = viewModel::setSmartWindow,
            setSensitivity = viewModel::setSensitivity,
            setSnooze = viewModel::setSnooze,
            setWarmScreen = viewModel::setWarmScreen,
            openPermissions = { nav.open(Routes.permissionsFor(PermissionsViewModel.NO_ALARM)) },
            setUpdatesByThemselves = viewModel::setUpdatesByThemselves,
            update = viewModel::update,
            openAbout = { nav.open(Routes.ABOUT) },
            openPrivacy = { nav.open(Routes.PRIVACY) },
        ),
    )
}

// Two quick presses must not open a screen twice, or leave the app from the last one.
private fun NavController.open(route: String) = navigate(route) { launchSingleTop = true }

private fun NavController.back() {
    if (previousBackStackEntry != null) popBackStack()
}
