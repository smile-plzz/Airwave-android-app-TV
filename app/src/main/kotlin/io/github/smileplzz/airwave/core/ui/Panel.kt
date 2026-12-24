package io.github.smileplzz.airwave.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.LocalContentColor

/**
 * A panel on the right edge, in its own window so focus returns to the same item when it closes.
 * It swallows the key release of the long press that opened it, which would otherwise activate its first row.
 */
@Composable
fun SidePanel(title: String, subtitle: String? = null, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        var armed by remember { mutableStateOf(false) }
        Box(
            Modifier.fillMaxSize().onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) armed = true
                !armed
            },
            contentAlignment = Alignment.CenterEnd,
        ) {
            CompositionLocalProvider(LocalContentColor provides AirwaveColors.Text) {
                Column(
                    Modifier.fillMaxHeight().width(400.dp).background(AirwaveColors.Surface)
                        .padding(horizontal = 28.dp, vertical = SafeArea.Vertical),
                ) {
                    Label(title, style = AirwaveType.Title, maxLines = 2)
                    subtitle?.let { MutedLabel(it, Modifier.padding(top = 4.dp), maxLines = 3) }
                    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
                }
            }
        }
    }
}

data class PanelOption(val key: String, val label: String, val trailing: String? = null)

/** Single-choice list, opened on the current choice. */
@Composable
fun OptionPanel(
    title: String,
    options: List<PanelOption>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    SidePanel(title, onDismiss = onDismiss) {
        val start = options.indexOfFirst { it.key == selected }.coerceAtLeast(0)
        val state = rememberLazyListState((start - 2).coerceAtLeast(0))
        val memory = remember { FocusMemory(options.getOrNull(start)?.key) }
        LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(options, key = { it.key }) { option ->
                ActionButton(
                    label = option.label,
                    trailing = option.trailing.orEmpty(),
                    selected = option.key == selected,
                    onClick = {
                        onSelect(option.key)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().remembersFocus(memory, option.key),
                )
            }
        }
    }
}
