package com.wakeiq.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wakeiq.BuildConfig
import com.wakeiq.R
import com.wakeiq.presentation.common.BackButton
import com.wakeiq.presentation.common.LinkRow
import com.wakeiq.presentation.common.ScreenBar
import com.wakeiq.presentation.common.rememberLinkOpener

/** How WakeIQ wakes you: what the settings mean, in the order they happen. */
@Composable
fun AboutScreen(onBack: () -> Unit) = ReadingScreen(stringResource(R.string.how_it_wakes_you), onBack) {
    Part(R.string.about_gentle_title, R.string.about_gentle_text)
    Part(R.string.about_smart_title, R.string.about_smart_text)
    Part(R.string.about_insist_title, R.string.about_insist_text)
    Part(R.string.about_nap_title, R.string.about_nap_text)
    Part(R.string.about_free_title, R.string.about_free_text)
    Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall)
}

@Composable
fun PrivacyPolicyScreen(updatesItself: Boolean, onBack: () -> Unit) =
    ReadingScreen(stringResource(R.string.privacy_policy), onBack) {
        val open = rememberLinkOpener()
        Part(
            R.string.privacy_short_title,
            if (updatesItself) R.string.privacy_short_full else R.string.privacy_short_foss,
        )
        Part(R.string.privacy_phone_title, R.string.privacy_phone_text)
        if (updatesItself) Part(R.string.privacy_updates_title, R.string.privacy_updates_text)
        Part(
            R.string.privacy_permissions_title,
            if (updatesItself) R.string.privacy_permissions_full else R.string.privacy_permissions_foss,
        )
        Part(R.string.privacy_contact_title, R.string.privacy_contact_text)
        LinkRow(stringResource(R.string.open_an_issue), { open("https://github.com/rajeshsub/WakeIQ/issues") })
        Text(stringResource(R.string.privacy_date), style = MaterialTheme.typography.bodySmall)
    }

@Composable
private fun ReadingScreen(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Scaffold(topBar = { ScreenBar(title, leading = { BackButton(onBack) }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 640.dp)
                .padding(16.dp, 4.dp, 16.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) { content() }
    }
}

@Composable
private fun Part(title: Int, text: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics {
                heading()
            },
        )
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
    }
}
