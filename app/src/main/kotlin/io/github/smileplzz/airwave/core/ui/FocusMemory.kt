package io.github.smileplzz.airwave.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/**
 * Remembers which item of a screen had focus, by key, and gives it back when the screen returns.
 * Compose restores scroll positions across navigation but not focus, and on a TV losing focus
 * means losing your place.
 */
@Stable
class FocusMemory(initial: String? = null) {
    var current: String? by mutableStateOf(initial)
        internal set
    internal var target: String? by mutableStateOf(initial)
    internal var pending by mutableStateOf(true)

    /** Moves focus to [key] as soon as that item is on screen. */
    fun request(key: String?) {
        target = key
        pending = key != null
    }

    companion object {
        val Saver = Saver<FocusMemory, String>(
            save = { it.current.orEmpty() },
            restore = { FocusMemory(it.ifEmpty { null }) },
        )
    }
}

@Composable
fun rememberFocusMemory(vararg inputs: Any?): FocusMemory =
    rememberSaveable(inputs = inputs, saver = FocusMemory.Saver) { FocusMemory() }

/** Sends focus to [default] when the screen is entered and nothing remembered is still there. */
@Composable
fun FocusMemory.Default(default: String?, exists: (String) -> Boolean) {
    LaunchedEffect(default) {
        val wanted = target
        if (pending && default != null && (wanted == null || !exists(wanted))) request(default)
    }
}

@Composable
fun Modifier.remembersFocus(memory: FocusMemory, key: String): Modifier {
    val requester = remember { FocusRequester() }
    val wanted by remember(memory, key) { derivedStateOf { memory.pending && memory.target == key } }
    if (wanted) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { requester.requestFocus() }
            memory.pending = false
        }
    }
    return this
        .focusRequester(requester)
        .onFocusChanged { if (it.hasFocus) memory.current = key }
}

internal fun Modifier.trackFocusIndex(onFocused: () -> Unit): Modifier =
    onFocusChanged { if (it.hasFocus) onFocused() }
