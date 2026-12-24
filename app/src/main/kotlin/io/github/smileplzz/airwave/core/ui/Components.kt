package io.github.smileplzz.airwave.core.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import androidx.compose.foundation.Image

/** Secondary text colour that stays readable when its surface is focused. */
val LocalMutedColor = compositionLocalOf { AirwaveColors.TextMuted }

/** The rail's focus target, so an empty screen can hand focus back instead of leaving none. */
val LocalRailFocus = compositionLocalOf { FocusRequester() }

/**
 * The one interactive surface in the app. Focus inverts it to near-white, which reads from across a room
 * on any panel, instead of relying on a subtle glow or outline.
 */
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
    container: Color = AirwaveColors.Surface,
    shape: Shape = AirwaveShapes.Medium,
    focusedScale: Float = 1.03f,
    content: @Composable BoxScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.onFocusChanged { focused = it.hasFocus },
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = focusedScale, pressedScale = 1f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) AirwaveColors.AccentMuted else container,
            contentColor = AirwaveColors.Text,
            focusedContainerColor = AirwaveColors.Focus,
            focusedContentColor = AirwaveColors.OnFocus,
            pressedContainerColor = AirwaveColors.Focus,
            pressedContentColor = AirwaveColors.OnFocus,
        ),
    ) {
        CompositionLocalProvider(
            LocalMutedColor provides if (focused) AirwaveColors.OnFocusMuted else AirwaveColors.TextMuted,
        ) { content() }
    }
}

@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = AirwaveType.Body,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    align: TextAlign? = null,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = if (color == Color.Unspecified) LocalContentColor.current else color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
    )
}

@Composable
fun MutedLabel(text: String, modifier: Modifier = Modifier, style: TextStyle = AirwaveType.Label, maxLines: Int = 1) =
    Label(text, modifier, style, LocalMutedColor.current, maxLines)

@Composable
fun ActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailing: String? = null,
    selected: Boolean = false,
) {
    FocusSurface(onClick, modifier, selected = selected, container = AirwaveColors.SurfaceHigh, focusedScale = 1.02f) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            icon?.let { Icon(it, contentDescription = null, Modifier.size(22.dp)) }
            Label(label, if (trailing != null) Modifier.weight(1f) else Modifier)
            trailing?.let { MutedLabel(it, Modifier.widthIn(max = 200.dp), AirwaveType.Body) }
        }
    }
}

/** Channel logo on a mid-tone plate, since logos are drawn for both light and dark backgrounds. */
@Composable
fun ChannelLogo(name: String, url: String?, modifier: Modifier = Modifier, shape: Shape = AirwaveShapes.Small) {
    Box(
        modifier.clip(shape).background(AirwaveColors.LogoPlate),
        contentAlignment = Alignment.Center,
    ) {
        val painter = rememberAsyncImagePainter(url)
        val state by painter.state.collectAsState()
        if (url == null || state !is AsyncImagePainter.State.Success) {
            Label(initials(name), style = AirwaveType.Heading, color = AirwaveColors.TextMuted)
        }
        if (url != null) {
            Image(painter, contentDescription = null, Modifier.fillMaxSize().padding(8.dp), contentScale = ContentScale.Fit)
        }
    }
}

private fun initials(name: String): String =
    name.split(' ', '-').filter { it.firstOrNull()?.isLetterOrDigit() == true }.take(2).joinToString("") { it.take(1) }.uppercase()

@Composable
fun Tag(text: String, color: Color = LocalMutedColor.current) {
    Label(
        text,
        Modifier.background(color.copy(alpha = 0.16f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
        AirwaveType.Label,
        color,
    )
}

@Composable
fun Spinner(modifier: Modifier = Modifier) {
    val angle by rememberInfiniteTransition(label = "spinner").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1_000, easing = LinearEasing)),
        label = "angle",
    )
    Canvas(modifier.size(40.dp)) {
        val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
        drawArc(AirwaveColors.SurfaceHigh, 0f, 360f, false, style = stroke)
        drawArc(AirwaveColors.Accent, angle, 90f, false, style = stroke)
    }
}

/** Full-screen message. With no [action] to focus, focus goes to the rail so the remote still works. */
@Composable
fun Message(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    val rail = LocalRailFocus.current
    if (action == null && !busy) LaunchedEffect(Unit) { runCatching { rail.requestFocus() } }
    Column(
        modifier.fillMaxSize().padding(PaddingValues(start = SafeArea.RailWidth)),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (busy) Spinner(Modifier.padding(bottom = 8.dp))
        Label(title, style = AirwaveType.Title)
        Label(
            body, Modifier.widthIn(max = 520.dp), AirwaveType.Body, AirwaveColors.TextMuted, maxLines = 4, align = TextAlign.Center,
        )
        action?.let { Box(Modifier.padding(top = 12.dp)) { it() } }
    }
}
