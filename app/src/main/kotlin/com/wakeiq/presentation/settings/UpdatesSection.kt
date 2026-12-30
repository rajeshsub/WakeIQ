package com.wakeiq.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wakeiq.BuildConfig
import com.wakeiq.R
import com.wakeiq.presentation.common.NeedsYouCard
import com.wakeiq.presentation.common.QuietButton
import com.wakeiq.presentation.common.SectionTitle
import com.wakeiq.presentation.common.SwitchRow
import com.wakeiq.presentation.common.TitleAndDetail
import com.wakeiq.presentation.common.isTextLarge
import com.wakeiq.update.UpdateState
import com.wakeiq.update.UpdateState.Phase

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UpdatesSection(update: UpdateState, isByItself: Boolean, actions: SettingsActions) {
    SectionTitle(stringResource(R.string.updates), SectionPadding)
    if (update.needsUser) {
        UpdateCard(update, actions.update, Modifier.padding(12.dp, 4.dp))
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp, 4.dp, 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            maxItemsInEachRow = if (isTextLarge()) 1 else 2,
        ) {
            TitleAndDetail(
                title = stringResource(R.string.version, BuildConfig.VERSION_NAME),
                detail = statusText(update, isByItself),
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            when (update.phase) {
                Phase.WAITING -> QuietButton(stringResource(R.string.install_now), actions.update)
                Phase.CHECKING, Phase.DOWNLOADING, Phase.INSTALLING -> Unit
                else -> QuietButton(stringResource(R.string.check_now), actions.update)
            }
        }
    }
    SwitchRow(
        title = stringResource(R.string.update_by_itself),
        detail = stringResource(R.string.update_by_itself_text),
        isOn = isByItself,
        onChange = actions.setUpdatesByThemselves,
    )
}

@Composable
private fun statusText(update: UpdateState, isByItself: Boolean): String {
    val version = update.version.orEmpty()
    return when (update.phase) {
        Phase.CHECKING -> stringResource(R.string.update_checking)
        Phase.DOWNLOADING -> stringResource(R.string.update_downloading, version)
        Phase.WAITING -> stringResource(
            if (isByItself) R.string.update_waiting else R.string.update_waiting_press,
            version,
        )
        Phase.INSTALLING -> stringResource(R.string.update_installing, version)
        Phase.FAILED -> stringResource(if (isByItself) R.string.update_failed else R.string.update_failed_press)
        Phase.REFUSED -> stringResource(R.string.update_refused, version)
        Phase.UP_TO_DATE -> stringResource(R.string.update_none)
        else -> stringResource(if (isByItself) R.string.update_not_yet else R.string.update_not_checked)
    }
}

/** An update that cannot go on without the user. */
@Composable
fun UpdateCard(update: UpdateState, onPress: () -> Unit, modifier: Modifier = Modifier) {
    val version = update.version.orEmpty()
    val isAllowed = update.phase != Phase.NEEDS_ALLOWING
    NeedsYouCard(
        title = stringResource(R.string.update_ready, version),
        why = stringResource(if (isAllowed) R.string.update_needs_press else R.string.update_needs_allowing),
        button = stringResource(if (isAllowed) R.string.update_install else R.string.update_allow),
        onClick = onPress,
        modifier = modifier,
    )
}
