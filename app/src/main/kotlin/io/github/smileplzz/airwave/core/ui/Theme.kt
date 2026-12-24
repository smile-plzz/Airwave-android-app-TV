package io.github.smileplzz.airwave.core.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import io.github.smileplzz.airwave.R

/** Near-black neutrals with a single indigo accent. Focus is always the one light surface on screen. */
object AirwaveColors {
    val Background = Color(0xFF0B0C10)
    val Surface = Color(0xFF15171D)
    val SurfaceHigh = Color(0xFF1F222B)
    val LogoPlate = Color(0xFF343845)
    val Text = Color(0xFFF2F3F7)
    val TextMuted = Color(0xFFABB0C0)
    val Accent = Color(0xFF8B91FF)
    val AccentMuted = Color(0xFF292C55)
    val Focus = Color(0xFFF2F3F7)
    val OnFocus = Color(0xFF0B0C10)
    val OnFocusMuted = Color(0xFF4A4E5C)
    val Warning = Color(0xFFFFB86B)
    val Scrim = Color(0xE60B0C10)
}

object AirwaveShapes {
    val Small = RoundedCornerShape(8.dp)
    val Medium = RoundedCornerShape(12.dp)
}

/** Keeps content inside the area every television actually shows. */
object SafeArea {
    val Horizontal = 48.dp
    val Vertical = 32.dp
    val RailWidth = 80.dp
}

@OptIn(ExperimentalTextApi::class)
private fun figtree(weight: FontWeight) =
    Font(R.font.figtree, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Figtree = FontFamily(
    figtree(FontWeight.Normal), figtree(FontWeight.Medium), figtree(FontWeight.SemiBold), figtree(FontWeight.Bold),
)

object AirwaveType {
    val Display = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 38.sp)
    val Title = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp)
    val Heading = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp)
    val Body = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp)
    val Label = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 19.sp)
}

@Composable
fun AirwaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AirwaveColors.Accent,
            background = AirwaveColors.Background,
            onBackground = AirwaveColors.Text,
            surface = AirwaveColors.Background,
            onSurface = AirwaveColors.Text,
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides AirwaveColors.Text, content = content)
    }
}
