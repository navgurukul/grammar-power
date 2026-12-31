package org.navgurukul.grammarpower.ui

import androidx.compose.runtime.Composable

/** The device's own Back (Android's back button or gesture). Where there is none, it does nothing. */
@Composable
expect fun SystemBack(enabled: Boolean = true, onBack: () -> Unit)
