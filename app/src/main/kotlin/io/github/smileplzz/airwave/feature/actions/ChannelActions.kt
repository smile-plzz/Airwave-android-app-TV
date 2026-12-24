package io.github.smileplzz.airwave.feature.actions

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import io.github.smileplzz.airwave.core.ui.ActionButton
import io.github.smileplzz.airwave.core.ui.AirwaveShapes
import io.github.smileplzz.airwave.core.ui.FocusMemory
import io.github.smileplzz.airwave.core.ui.SidePanel
import io.github.smileplzz.airwave.core.ui.remembersFocus
import io.github.smileplzz.airwave.domain.model.Channel
import java.net.URLEncoder

/** Opened by holding OK on any channel. */
@Composable
fun ChannelActionsPanel(
    channel: Channel,
    summary: String,
    isFavourite: Boolean,
    onPlay: (() -> Unit)?,
    onToggleFavourite: () -> Unit,
    onDismiss: () -> Unit,
) {
    var reporting by remember { mutableStateOf(false) }
    if (reporting) {
        ReportPanel(channel, onDismiss)
        return
    }
    SidePanel(channel.name, summary, onDismiss) {
        val memory = remember { FocusMemory("first") }
        val first = Modifier.fillMaxWidth().remembersFocus(memory, "first")
        if (onPlay != null) {
            ActionButton("Watch", { onDismiss(); onPlay() }, first, Icons.Rounded.PlayArrow)
        }
        ActionButton(
            label = if (isFavourite) "Remove from favourites" else "Add to favourites",
            icon = if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            onClick = { onToggleFavourite(); onDismiss() },
            modifier = if (onPlay == null) first else Modifier.fillMaxWidth(),
        )
        ActionButton("Report a problem", { reporting = true }, Modifier.fillMaxWidth(), Icons.Rounded.Flag)
    }
}

/** Streams are maintained by iptv-org, so reports go there. A TV has no good browser; a phone does. */
@Composable
fun ReportPanel(channel: Channel, onDismiss: () -> Unit) {
    SidePanel(
        title = "Report ${channel.name}",
        subtitle = "Scan with your phone to open the iptv-org report form for this stream. " +
            "Copyright holders can request removal from the same page.",
        onDismiss = onDismiss,
    ) {
        QrCode(reportUrl(channel))
        val memory = remember { FocusMemory("done") }
        ActionButton("Done", onDismiss, Modifier.padding(top = 12.dp).fillMaxWidth().remembersFocus(memory, "done"))
    }
}

internal fun reportUrl(channel: Channel): String {
    fun encode(text: String) = URLEncoder.encode(text, "UTF-8")
    return "https://github.com/iptv-org/iptv/issues/new?template=3_streams_report.yml" +
        "&title=${encode("Report: ${channel.name}")}&stream_url=${encode(channel.streamUrl)}"
}

@Composable
fun QrCode(content: String, modifier: Modifier = Modifier) {
    val image = remember(content) {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            if (matrix[index % matrix.width, index / matrix.width]) 0xFF0B0C10.toInt() else 0xFFFFFFFF.toInt()
        }
        createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
        }.asImageBitmap()
    }
    Image(
        bitmap = image,
        contentDescription = "QR code",
        modifier = modifier.background(Color.White, AirwaveShapes.Medium).padding(12.dp).size(168.dp),
        filterQuality = FilterQuality.None,
    )
}
