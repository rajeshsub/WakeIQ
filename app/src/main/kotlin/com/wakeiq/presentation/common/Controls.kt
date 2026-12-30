package com.wakeiq.presentation.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakeiq.R
import com.wakeiq.presentation.theme.WakeIQTheme
import timber.log.Timber
import java.time.LocalTime

/** The smallest height of anything that takes a press. */
val TouchTarget = 48.dp

val CardShape = RoundedCornerShape(18.dp)

/** A time in large digits with its small "AM". Read aloud as one time. */
@Composable
fun BigTime(
    time: LocalTime,
    clock: ClockText,
    style: TextStyle,
    halfSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    val half = clock.half(time)
    val spoken = clock.full(time)
    Text(
        text = buildAnnotatedString {
            append(clock.digits(time))
            if (half.isNotEmpty()) {
                withStyle(SpanStyle(fontSize = halfSize, letterSpacing = 0.sp)) { append("\u00A0$half") }
            }
        },
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
    )
}

/** A screen's title bar. Its actions are words, with an icon beside them. */
@Composable
fun ScreenBar(title: String, leading: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        },
        navigationIcon = { leading?.invoke() },
        actions = actions,
    )
}

@Composable
fun BarButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = TouchTarget),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) { IconAndText(icon, text) }
}

@Composable
fun BackButton(onClick: () -> Unit) = BarButton(stringResource(R.string.nav_back), Glyphs.Back, onClick)

@Composable
fun IconAndText(icon: ImageVector?, text: String) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(22.dp))
    }
    Text(text, style = MaterialTheme.typography.labelLarge)
}

@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
) {
    Button(onClick, modifier.heightIn(min = TouchTarget), enabled = isEnabled, colors = colors) {
        IconAndText(null, text)
    }
}

@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color? = null,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = TouchTarget),
        colors = ButtonDefaults.textButtonColors(contentColor = color ?: MaterialTheme.colorScheme.primary),
    ) { IconAndText(icon, text) }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) = Text(
    text = text,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
    modifier = modifier.semantics { heading() },
)

@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) = Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier,
)

/** A row that opens something. */
@Composable
fun LinkRow(title: String, onClick: () -> Unit, detail: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(
            onClick = onClick,
            role = Role.Button,
        ).heightIn(min = 56.dp).padding(16.dp, 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitleAndDetail(title, detail, Modifier.weight(1f))
        Icon(Glyphs.Next, contentDescription = null, modifier = Modifier.size(20.dp))
    }
}

/** A row that turns something on and off, wherever it is pressed. */
@Composable
fun SwitchRow(title: String, detail: String?, isOn: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isOn, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp)
            .padding(16.dp, 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitleAndDetail(title, detail, Modifier.weight(1f))
        Switch(checked = isOn, onCheckedChange = null)
    }
}

@Composable
fun TitleAndDetail(title: String, detail: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The gold card for what only the user can do. It goes by itself once it is done. */
@Composable
fun NeedsYouCard(title: String, why: String, button: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WakeIQTheme.colors.notice
    Surface(modifier.fillMaxWidth(), shape = CardShape, color = colors.background, contentColor = colors.content) {
        Column(Modifier.padding(16.dp)) {
            NeedsYouMark()
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 6.dp).semantics {
                    heading()
                },
            )
            Text(why, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 3.dp))
            MainButton(
                text = button,
                onClick = onClick,
                modifier = Modifier.padding(top = 12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.button, contentColor = colors.onButton),
            )
        }
    }
}

@Composable
fun NeedsYouMark() {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Glyphs.NeedsYou, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.needs_you), style = MaterialTheme.typography.titleSmall)
    }
}

/** Keeps what stands at the bottom of a screen clear of the phone's own bars. */
@Composable
fun Modifier.navigationSafe(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))

private const val LARGE_TEXT = 1.4f

/** Whether the phone's text is so large that things meant to stand side by side need a line each. */
@Composable
fun isTextLarge(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT

/** Opens a web page. On a phone without a browser it does nothing, where Android would end the app. */
@Composable
fun rememberLinkOpener(): (String) -> Unit {
    val links = LocalUriHandler.current
    return { address ->
        try {
            links.openUri(address)
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "Nothing here can open a web page")
        }
    }
}
