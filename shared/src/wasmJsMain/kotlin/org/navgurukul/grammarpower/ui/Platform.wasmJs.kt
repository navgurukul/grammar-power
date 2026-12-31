package org.navgurukul.grammarpower.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/**
 * Back in a browser: the browser's Back button and Esc (the page passes both to [dispatch]). Like Android's back
 * dispatcher, the handler added last (the innermost screen or sheet) that is enabled gets it.
 */
object WebBack {
    private class Handler(val enabled: () -> Boolean, val onBack: () -> Unit)
    private val handlers = mutableListOf<Handler>()

    /** Runs the newest enabled handler; false if none took it. */
    fun dispatch(): Boolean {
        val h = handlers.lastOrNull { it.enabled() } ?: return false
        h.onBack()
        return true
    }

    @Composable
    internal fun Register(enabled: Boolean, onBack: () -> Unit) {
        val on by rememberUpdatedState(enabled)
        val run by rememberUpdatedState(onBack)
        DisposableEffect(Unit) {
            val h = Handler({ on }, { run() })
            handlers += h
            onDispose { handlers -= h }
        }
    }
}

@Composable
actual fun SystemBack(enabled: Boolean, onBack: () -> Unit) = WebBack.Register(enabled, onBack)
