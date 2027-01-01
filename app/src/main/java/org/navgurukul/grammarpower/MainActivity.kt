package org.navgurukul.grammarpower

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.navgurukul.grammarpower.ui.GrammarPowerApp
import java.lang.ref.WeakReference

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels { viewModelFactory { initializer { AppViewModel(AndroidHost(application)) } } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The status and navigation bars come from the theme (res/values*/themes.xml): the app's light background
        // with dark icons, even when the phone is in dark mode. Android 15 and later draw the app behind the bars by
        // themselves, and the screens pad for them. No enableEdgeToEdge(): it calls window APIs that Android 15
        // deprecates (status/navigation bar colours, the cutout mode), and Play lists them as a recommended fix.
        Foreground.activity = WeakReference(this)
        if (savedInstanceState == null) { logOpen(intent); shortcut(intent); appLink(intent) }
        setContent { GrammarPowerApp(vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        logOpen(intent)
        shortcut(intent)
        appLink(intent)
    }

    /** A link from Word Power: grammarpower://lesson/<id>. */
    private fun appLink(i: Intent?) {
        val uri = i?.data?.takeIf { it.scheme == "grammarpower" } ?: return
        i.data = null
        vm.openLink(uri.toString())
    }

    override fun onResume() {
        super.onResume()
        Foreground.activity = WeakReference(this)
        Reminders.rearm(this)
    }

    private fun shortcut(i: Intent?) {
        if (i?.action == PRACTICE) { i.action = null; vm.openFromShortcut() }
    }

    companion object { const val PRACTICE = "org.navgurukul.grammarpower.PRACTICE" }

    private fun logOpen(i: Intent?) {
        i?.getStringExtra(Reminders.OPENED_FROM)?.let { Analytics.event(this, "reminder_open", "source" to it) }
    }
}
