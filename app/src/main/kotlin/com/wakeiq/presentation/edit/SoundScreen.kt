package com.wakeiq.presentation.edit

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wakeiq.R
import com.wakeiq.domain.model.BundledSound
import com.wakeiq.domain.model.SoundCategory
import com.wakeiq.presentation.common.BackButton
import com.wakeiq.presentation.common.CardShape
import com.wakeiq.presentation.common.Glyphs
import com.wakeiq.presentation.common.QuietButton
import com.wakeiq.presentation.common.ScreenBar
import com.wakeiq.presentation.common.SectionTitle
import com.wakeiq.presentation.common.TitleAndDetail

/** A tap picks a sound and plays a few seconds of it. */
@Composable
fun SoundScreen(state: EditUiState, actions: SoundActions) {
    BackHandler(onBack = actions.back)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let(actions.addOwn) }
    Scaffold(
        topBar = { ScreenBar(stringResource(R.string.sound), leading = { BackButton(actions.back) }) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).selectableGroup(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item { ChooseFile(state.sounds) { picker.launch("audio/*") } }
            state.editing.ownSoundName?.let { name ->
                item {
                    SoundRow(
                        name = name,
                        detail = if (state.editing.isOwnSoundGone) stringResource(R.string.own_sound_gone) else null,
                        isOn = true,
                        isPlaying = state.sounds.isOwnSample,
                        onPick = actions.playOwn,
                        onStop = actions.stop,
                    )
                }
            }
            SoundCategory.entries.forEach { category ->
                item {
                    SectionTitle(stringResource(category.displayNameRes), Modifier.padding(16.dp, 18.dp, 16.dp, 6.dp))
                }
                items(BundledSound.entries.filter { it.category == category }) { sound ->
                    SoundRow(
                        name = stringResource(sound.displayNameRes),
                        detail = null,
                        isOn = state.draft.ownSound == null && state.draft.sound == sound,
                        isPlaying = state.sounds.sample == sound,
                        onPick = { actions.pick(sound) },
                        onStop = actions.stop,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChooseFile(sounds: SoundState, onChoose: () -> Unit) {
    Surface(
        modifier = Modifier.padding(12.dp, 0.dp, 12.dp, 8.dp),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !sounds.isAdding, role = Role.Button, onClick = onChoose)
                .heightIn(min = 72.dp)
                .padding(16.dp, 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (sounds.isAdding) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Icon(Glyphs.File, contentDescription = null, modifier = Modifier.size(22.dp))
            }
            val detail = when {
                sounds.isAdding -> R.string.adding_file
                sounds.couldNotAdd -> R.string.could_not_add_file
                else -> R.string.choose_file_text
            }
            TitleAndDetail(
                title = stringResource(R.string.choose_file),
                detail = stringResource(detail),
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            Icon(Glyphs.Next, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SoundRow(
    name: String,
    detail: String?,
    isOn: Boolean,
    isPlaying: Boolean,
    onPick: () -> Unit,
    onStop: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (isOn) colors.onPrimaryContainer else colors.onSurface
    Surface(color = if (isOn) colors.primaryContainer else colors.surface, contentColor = content) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = isOn, role = Role.RadioButton, onClick = onPick)
                .heightIn(min = 56.dp)
                .padding(16.dp, 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = isOn,
                onClick = null,
                colors = RadioButtonDefaults.colors(selectedColor = content, unselectedColor = colors.outline),
            )
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.bodyLarge)
                val more = if (isPlaying) stringResource(R.string.playing_sample) else detail
                if (more != null) Text(more, style = MaterialTheme.typography.bodySmall)
            }
            if (isPlaying) QuietButton(stringResource(R.string.stop), onStop, icon = Glyphs.Stop, color = content)
        }
    }
}
